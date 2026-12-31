package org.telegram.messenger;

import android.content.SharedPreferences;
import android.util.Xml;

import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.MathContext;
import java.net.URL;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import javax.net.ssl.HttpsURLConnection;

/** One catalog request for all currencies. Message contents never enter the request. */
public final class OriGramCurrencyRates {
    private static final String URL_RATES = "https://www.cbr.ru/scripts/XML_daily.asp";
    private static final long MAX_AGE = 6 * 60 * 60 * 1000L;
    private static Snapshot memory;

    public static final class Snapshot {
        public final String date;
        final long fetched;
        final Map<String, BigDecimal> rates;
        Snapshot(String date, long fetched, Map<String, BigDecimal> rates) {
            this.date = date;
            this.fetched = fetched;
            this.rates = rates;
        }
        public BigDecimal convert(BigDecimal amount, String from, String to) {
            BigDecimal a = rates.get(from), b = rates.get(to);
            if (a == null || b == null || b.signum() <= 0) return null;
            return amount.multiply(a).divide(b, MathContext.DECIMAL128);
        }
    }

    public static synchronized Snapshot get() {
        if (memory == null) memory = restore();
        long age = memory == null ? Long.MAX_VALUE : System.currentTimeMillis() - memory.fetched;
        if (age >= 0 && age < MAX_AGE) return memory;
        try {
            Snapshot next = fetch();
            memory = next;
            store(next);
        } catch (Exception e) {
            FileLog.e(e);
        }
        return memory;
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_currency_rates", 0);
    }

    private static Snapshot restore() {
        try {
            JSONObject data = new JSONObject(prefs().getString("snapshot", "{}"));
            JSONObject values = data.getJSONObject("rates");
            Map<String, BigDecimal> rates = new HashMap<>();
            Iterator<String> keys = values.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                BigDecimal rate = new BigDecimal(values.getString(key));
                if (rate.signum() > 0) rates.put(key, rate);
            }
            if (!rates.containsKey("USD") || !rates.containsKey("EUR")) return null;
            return new Snapshot(data.getString("date"), data.getLong("fetched"), rates);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static void store(Snapshot snapshot) throws Exception {
        JSONObject data = new JSONObject(), values = new JSONObject();
        for (Map.Entry<String, BigDecimal> e : snapshot.rates.entrySet()) values.put(e.getKey(), e.getValue().toPlainString());
        data.put("rates", values);
        data.put("date", snapshot.date);
        data.put("fetched", snapshot.fetched);
        prefs().edit().putString("snapshot", data.toString()).apply();
    }

    private static Snapshot fetch() throws Exception {
        HttpsURLConnection connection = (HttpsURLConnection) new URL(URL_RATES).openConnection();
        connection.setConnectTimeout(7000);
        connection.setReadTimeout(7000);
        connection.setInstanceFollowRedirects(false);
        try {
            if (connection.getResponseCode() != 200) throw new java.io.IOException("Exchange rate HTTP " + connection.getResponseCode());
            try (InputStream input = connection.getInputStream()) {
                XmlPullParser parser = Xml.newPullParser();
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false);
                parser.setInput(input, null);
                Map<String, BigDecimal> rates = new HashMap<>();
                rates.put("RUB", BigDecimal.ONE);
                String date = null, code = null, nominal = null, value = null;
                int event;
                while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG) {
                        switch (parser.getName()) {
                            case "ValCurs": date = parser.getAttributeValue(null, "Date"); break;
                            case "Valute": code = nominal = value = null; break;
                            case "CharCode": code = parser.nextText(); break;
                            case "Nominal": nominal = parser.nextText(); break;
                            case "Value": value = parser.nextText(); break;
                        }
                    } else if (event == XmlPullParser.END_TAG && "Valute".equals(parser.getName())
                            && code != null && nominal != null && value != null && code.matches("[A-Z]{3}")) {
                        BigDecimal n = new BigDecimal(nominal.trim()), v = new BigDecimal(value.trim().replace(',', '.'));
                        if (n.signum() > 0 && v.signum() > 0) rates.put(code, v.divide(n, MathContext.DECIMAL128));
                    }
                }
                if (date == null || !rates.containsKey("USD") || !rates.containsKey("EUR")) {
                    throw new java.io.IOException("Incomplete exchange rate catalog");
                }
                return new Snapshot(date, System.currentTimeMillis(), rates);
            }
        } finally {
            connection.disconnect();
        }
    }

    private OriGramCurrencyRates() {}
}
