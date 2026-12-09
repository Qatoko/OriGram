package org.telegram.messenger;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.PointF;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.view.Gravity;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.URLSpan;
import android.text.method.LinkMovementMethod;

import androidx.core.util.Consumer;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraUpdate;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.location.LocationComponent;
import org.maplibre.android.location.LocationComponentActivationOptions;
import org.maplibre.android.location.engine.LocationEngine;
import org.maplibre.android.location.engine.LocationEngineCallback;
import org.maplibre.android.location.engine.LocationEngineDefault;
import org.maplibre.android.location.engine.LocationEngineRequest;
import org.maplibre.android.location.engine.LocationEngineResult;
import org.maplibre.android.location.modes.CameraMode;
import org.maplibre.android.location.modes.RenderMode;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapLibreMapOptions;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.maps.UiSettings;
import org.maplibre.android.style.layers.FillLayer;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.PropertyValue;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Polygon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// SPDX-License-Identifier: GPL-2.0-only
// Adapted for OriGram from Pluma Android's MAPS_JAVA adapter (GPL-2.0):
// https://github.com/sckraaa/pluma-android/blob/main/ci/patch.py
// Changes: OpenFreeMap public styles, no Pluma server config, OriGram naming.
public class OriGramMapsProvider implements IMapsProvider {

    public static final int STYLE_AUTO = 100;
    public static final int STYLE_LIBERTY = 101;
    public static final int STYLE_BRIGHT = 102;
    public static final int STYLE_POSITRON = 103;
    public static final int STYLE_DARK = 104;
    public static final int STYLE_FIORD = 105;

    public static boolean isStyleId(int id) {
        return id >= STYLE_AUTO && id <= STYLE_FIORD;
    }

    private static android.content.SharedPreferences stylePreferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_maps", Context.MODE_PRIVATE);
    }

    public static int getSelectedStyle() {
        int id = stylePreferences().getInt("style", STYLE_AUTO);
        return isStyleId(id) ? id : STYLE_AUTO;
    }

    public static void selectStyle(int id) {
        if (isStyleId(id) && id != getSelectedStyle()) {
            stylePreferences().edit().putInt("style", id).apply();
        }
    }

    private static String styleName(boolean dark) {
        switch (getSelectedStyle()) {
            case STYLE_LIBERTY: return "liberty";
            case STYLE_BRIGHT: return "bright";
            case STYLE_POSITRON: return "positron";
            case STYLE_DARK: return "dark";
            case STYLE_FIORD: return "fiord";
            default: return dark ? "dark" : "liberty";
        }
    }

    // The screens ask for getMaxZoomLevel() - 4 (a street) and getMinZoomLevel() + 4 (a country), as with
    // zoom levels of 256-pixel tiles; MapLibre's levels are of 512-pixel tiles, one lower for the same scale.
    private static final double MIN_ZOOM = 1;
    private static final double MAX_ZOOM = 20;
    private static final double EARTH_RADIUS = 6371009;
    private static final int CIRCLE_POINTS = 72;
    private static final long LOCATION_INTERVAL = 1000;

    private static boolean initialized;

    @Override
    public void initializeMaps(Context context) {
        initialize(context);
    }

    private static void initialize(Context context) {
        if (initialized) {
            return;
        }
        MapLibre.getInstance(context.getApplicationContext());
        initialized = true;
    }

    @Override
    public IMapView onCreateMapView(Context context) {
        initialize(context);
        return new OriGramMapView(context, "https://tiles.openfreemap.org/styles/");
    }

    @Override
    public IMarkerOptions onCreateMarkerOptions() {
        return new OriGramMarkerOptions();
    }

    @Override
    public ICircleOptions onCreateCircleOptions() {
        return new OriGramCircleOptions();
    }

    @Override
    public ILatLngBoundsBuilder onCreateLatLngBoundsBuilder() {
        return new OriGramLatLngBoundsBuilder();
    }

    @Override
    public ICameraUpdate newCameraUpdateLatLng(LatLng latLng) {
        return new OriGramCameraUpdate(CameraUpdateFactory.newLatLng(toMapLibre(latLng)), false);
    }

    @Override
    public ICameraUpdate newCameraUpdateLatLngZoom(LatLng latLng, float zoom) {
        return new OriGramCameraUpdate(CameraUpdateFactory.newLatLngZoom(toMapLibre(latLng), zoom), false);
    }

    @Override
    public ICameraUpdate newCameraUpdateLatLngBounds(ILatLngBounds bounds, int padding) {
        return new OriGramCameraUpdate(CameraUpdateFactory.newLatLngBounds(((OriGramLatLngBounds) bounds).bounds, padding), true);
    }

    // The screens ask for the night style by its resource; any other resource and setMapStyle(null) are the day style.
    @Override
    public IMapStyleOptions loadRawResourceStyle(Context context, int resId) {
        return new OriGramMapStyle(resId == R.raw.mapstyle_night);
    }

    // The map is in the app itself: the check before the location screens always finds it installed.
    @Override
    public String getMapsAppPackageName() {
        return ApplicationLoader.applicationContext.getPackageName();
    }

    @Override
    public int getInstallMapsString() {
        return R.string.InstallGoogleMaps;
    }

    private static org.maplibre.android.geometry.LatLng toMapLibre(LatLng latLng) {
        return new org.maplibre.android.geometry.LatLng(latLng.latitude, latLng.longitude);
    }

    private static LatLng fromMapLibre(org.maplibre.android.geometry.LatLng latLng) {
        return latLng == null ? new LatLng(0, 0) : new LatLng(latLng.getLatitude(), latLng.getLongitude());
    }

    private static org.maplibre.geojson.Point toPoint(LatLng latLng) {
        return org.maplibre.geojson.Point.fromLngLat(latLng.longitude, latLng.latitude);
    }

    // A circle of radius metres around center on the sphere, as a polygon.
    private static Polygon circlePolygon(LatLng center, double radius) {
        double lat = Math.toRadians(center.latitude);
        double lng = Math.toRadians(center.longitude);
        double d = radius / EARTH_RADIUS;
        List<org.maplibre.geojson.Point> ring = new ArrayList<>(CIRCLE_POINTS + 1);
        for (int i = 0; i < CIRCLE_POINTS; i++) {
            double bearing = 2 * Math.PI * i / CIRCLE_POINTS;
            double lat2 = Math.asin(Math.sin(lat) * Math.cos(d) + Math.cos(lat) * Math.sin(d) * Math.cos(bearing));
            double lng2 = lng + Math.atan2(Math.sin(bearing) * Math.sin(d) * Math.cos(lat), Math.cos(d) - Math.sin(lat) * Math.sin(lat2));
            ring.add(org.maplibre.geojson.Point.fromLngLat(Math.toDegrees(lng2), Math.toDegrees(lat2)));
        }
        ring.add(ring.get(0));
        return Polygon.fromLngLats(Collections.singletonList(ring));
    }

    // A bitmap shown pixel for pixel, as the screens draw them: MapLibre takes an image's scale from its density.
    private static Bitmap screenBitmap(Bitmap bitmap) {
        int dpi = ApplicationLoader.applicationContext.getResources().getDisplayMetrics().densityDpi;
        if (bitmap.getDensity() == dpi) {
            return bitmap;
        }
        Bitmap copy = bitmap.copy(Bitmap.Config.ARGB_8888, false);
        if (copy == null) {
            return bitmap;
        }
        copy.setDensity(dpi);
        return copy;
    }

    public final static class OriGramMapView implements IMapView {
        private final FrameLayout view;
        private final MapView mapView;
        private final String styleBase;
        private final TextView attribution;

        private ITouchInterceptor dispatchInterceptor;
        private ITouchInterceptor interceptInterceptor;
        private Runnable onLayoutListener;

        private OriGramMap map;
        private boolean created;
        private boolean started;
        private boolean resumed;
        private boolean destroyed;
        private final Runnable repaint = () -> {
            if (!destroyed && resumed && map != null && viewIsVisible()) {
                map.requestRepaint();
            }
        };

        private boolean viewIsVisible() {
            return view != null && view.isShown() && view.getWindowVisibility() == View.VISIBLE;
        }

        private void refreshRenderer() {
            if (destroyed || !resumed || map == null || !viewIsVisible()) return;
            view.removeCallbacks(repaint);
            repaint.run();
            view.postOnAnimation(repaint);
            view.postDelayed(repaint, 120);
            view.postDelayed(repaint, 350);
        }

        private OriGramMapView(Context context, String styleBase) {
            this.styleBase = styleBase;
            view = new FrameLayout(context) {
                @Override
                public void onWindowFocusChanged(boolean hasWindowFocus) {
                    super.onWindowFocusChanged(hasWindowFocus);
                    if (hasWindowFocus) refreshRenderer();
                }

                @Override
                protected void onWindowVisibilityChanged(int visibility) {
                    super.onWindowVisibilityChanged(visibility);
                    if (visibility == View.VISIBLE) refreshRenderer();
                }

                @Override
                public boolean dispatchTouchEvent(MotionEvent ev) {
                    if (dispatchInterceptor != null) {
                        return dispatchInterceptor.onInterceptTouchEvent(ev, super::dispatchTouchEvent);
                    }
                    return super.dispatchTouchEvent(ev);
                }

                @Override
                public boolean onInterceptTouchEvent(MotionEvent ev) {
                    if (interceptInterceptor != null) {
                        return interceptInterceptor.onInterceptTouchEvent(ev, super::onInterceptTouchEvent);
                    }
                    return super.onInterceptTouchEvent(ev);
                }

                @Override
                protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                    super.onLayout(changed, left, top, right, bottom);
                    if (map != null) {
                        map.onLayout();
                    }
                    if (onLayoutListener != null) {
                        onLayoutListener.run();
                    }
                }
            };
            if (styleBase == null) {
                mapView = null;
                attribution = null;
                return;
            }
            // A texture, not a surface: the map moves, fades and is clipped with the sheets over it, and the
            // glass of the location screen draws it from its texture (LocationActivity, attachMapSurface).
            MapLibreMapOptions options = MapLibreMapOptions.createFromAttributes(context)
                    .textureMode(true)
                    .foregroundLoadColor(Color.TRANSPARENT)
                    .minZoomPreference(MIN_ZOOM)
                    .maxZoomPreference(MAX_ZOOM)
                    .compassEnabled(false)
                    .logoEnabled(false)
                    // Replace the SDK info icon with explicit linked attribution below.
                    .attributionEnabled(false);
            mapView = new MapView(context, options);
            view.addView(mapView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            attribution = new TextView(context);
            attribution.setTextSize(10);
            attribution.setTextColor(Color.WHITE);
            attribution.setLinkTextColor(Color.WHITE);
            attribution.setSingleLine(true);
            attribution.setPadding(AndroidUtilities.dp(2), 0, AndroidUtilities.dp(2), 0);
            attribution.setShadowLayer(AndroidUtilities.dp(1), 0, 0, Color.BLACK);
            String credit = "© OpenMapTiles · © OpenStreetMap";
            SpannableString links = new SpannableString(credit);
            links.setSpan(new URLSpan("https://openmaptiles.org/"), 0, credit.indexOf(" · "), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            links.setSpan(new URLSpan("https://www.openstreetmap.org/copyright"), credit.lastIndexOf("©"), credit.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            attribution.setText(links);
            attribution.setMovementMethod(LinkMovementMethod.getInstance());
            FrameLayout.LayoutParams creditParams = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.LEFT);
            creditParams.leftMargin = AndroidUtilities.dp(4);
            creditParams.bottomMargin = AndroidUtilities.dp(3);
            view.addView(attribution, creditParams);
        }

        private void setAttributionPadding(int left, int bottom) {
            if (attribution == null) return;
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) attribution.getLayoutParams();
            int newLeft = AndroidUtilities.dp(4) + left;
            int newBottom = AndroidUtilities.dp(3) + bottom;
            if (params.leftMargin != newLeft || params.bottomMargin != newBottom) {
                params.leftMargin = newLeft;
                params.bottomMargin = newBottom;
                attribution.setLayoutParams(params);
            }
        }

        private void updateAttributionContrast(boolean dark) {
            if (attribution == null) return;
            int color = dark ? 0xFFE0E0E0 : 0xFF333333;
            attribution.setTextColor(color);
            attribution.setLinkTextColor(color);
            attribution.setShadowLayer(AndroidUtilities.dp(1), 0, 0, dark ? Color.BLACK : Color.WHITE);
        }

        private String styleUrl(boolean dark) {
            return styleBase + styleName(dark);
        }

        @Override
        public void setOnDispatchTouchEventInterceptor(ITouchInterceptor touchInterceptor) {
            dispatchInterceptor = touchInterceptor;
        }

        @Override
        public void setOnInterceptTouchEventInterceptor(ITouchInterceptor touchInterceptor) {
            interceptInterceptor = touchInterceptor;
        }

        @Override
        public void setOnLayoutListener(Runnable callback) {
            onLayoutListener = callback;
        }

        @Override
        public View getView() {
            return view;
        }

        // Without the server's maps the callback never comes, as with no map service: the screens keep no map.
        @Override
        public void getMapAsync(Consumer<IMap> callback) {
            if (mapView == null || destroyed) {
                return;
            }
            mapView.getMapAsync(maplibreMap -> {
                if (destroyed) {
                    return;
                }
                if (map == null) {
                    map = new OriGramMap(this, maplibreMap);
                }
                callback.accept(map);
                map.start();
                refreshRenderer();
            });
        }

        // The screens call onCreate once off the main thread to warm up the map service; MapLibre's views
        // are made on the main thread only, once.
        @Override
        public void onCreate(Bundle savedInstance) {
            if (mapView == null || created || destroyed || Looper.myLooper() != Looper.getMainLooper()) {
                return;
            }
            created = true;
            mapView.onCreate(savedInstance);
        }

        // MapLibre also has onStart and onStop, which the screens do not call: tiles load only between them.
        @Override
        public void onResume() {
            if (mapView == null || destroyed) return;
            if (resumed) {
                refreshRenderer();
                return;
            }
            if (!started) {
                started = true;
                mapView.onStart();
            }
            resumed = true;
            mapView.onResume();
            if (map != null) {
                map.onResume();
            }
            refreshRenderer();
        }

        @Override
        public void onPause() {
            if (mapView == null || destroyed) {
                return;
            }
            view.removeCallbacks(repaint);
            if (resumed) {
                resumed = false;
                if (map != null) {
                    map.onPause();
                }
                mapView.onPause();
            }
            if (started) {
                started = false;
                mapView.onStop();
            }
        }

        @Override
        public void onDestroy() {
            if (mapView == null || destroyed) {
                return;
            }
            onPause();
            destroyed = true;
            if (map != null) {
                map.onDestroy();
            }
            mapView.onDestroy();
        }

        @Override
        public void onLowMemory() {
            if (mapView != null && !destroyed) {
                mapView.onLowMemory();
            }
        }
    }

    public final static class OriGramMap implements IMap {
        private final OriGramMapView owner;
        private final MapLibreMap map;

        private boolean started;
        private boolean dark;
        private String styleUrl;
        private CameraUpdate pendingBounds;
        private Style style;
        private boolean rendered;
        private Runnable onMapLoaded;

        private final ArrayList<OriGramMarker> markers = new ArrayList<>();
        private final ArrayList<OriGramCircle> circles = new ArrayList<>();
        private int lastId;

        private Runnable onCameraIdle;
        private Runnable onCameraMove;
        private OnCameraMoveStartedListener onCameraMoveStarted;
        private OnMarkerClickListener onMarkerClick;

        private boolean myLocation;
        private boolean locationUpdates;
        private Consumer<Location> onMyLocationChange;
        private LocationEngine locationEngine;
        private final LocationEngineRequest locationRequest = new LocationEngineRequest.Builder(LOCATION_INTERVAL)
                .setPriority(LocationEngineRequest.PRIORITY_HIGH_ACCURACY)
                .build();
        private final LocationEngineCallback<LocationEngineResult> locationCallback = new LocationEngineCallback<LocationEngineResult>() {
            @Override
            public void onSuccess(LocationEngineResult result) {
                Location location = result == null ? null : result.getLastLocation();
                if (location != null && onMyLocationChange != null && locationUpdates) {
                    onMyLocationChange.accept(location);
                }
            }

            @Override
            public void onFailure(Exception exception) {
                FileLog.e(exception);
            }
        };

        private OriGramMap(OriGramMapView owner, MapLibreMap map) {
            this.owner = owner;
            this.map = map;
            map.addOnCameraIdleListener(() -> {
                if (onCameraIdle != null) {
                    onCameraIdle.run();
                }
            });
            map.addOnCameraMoveListener(() -> {
                if (onCameraMove != null) {
                    onCameraMove.run();
                }
            });
            // The reasons are matched by name: MapLibre numbers them differently.
            map.addOnCameraMoveStartedListener(reason -> {
                if (onCameraMoveStarted == null) {
                    return;
                }
                int outReason;
                switch (reason) {
                    default:
                    case MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE:
                        outReason = OnCameraMoveStartedListener.REASON_GESTURE;
                        break;
                    case MapLibreMap.OnCameraMoveStartedListener.REASON_API_ANIMATION:
                        outReason = OnCameraMoveStartedListener.REASON_API_ANIMATION;
                        break;
                    case MapLibreMap.OnCameraMoveStartedListener.REASON_DEVELOPER_ANIMATION:
                        outReason = OnCameraMoveStartedListener.REASON_DEVELOPER_ANIMATION;
                        break;
                }
                onCameraMoveStarted.onCameraMoveStarted(outReason);
            });
            map.addOnMapClickListener(this::onMapClick);
            owner.mapView.addOnDidFinishRenderingMapListener(fully -> {
                if (!fully || rendered || style == null) {
                    return;
                }
                rendered = true;
                if (onMapLoaded != null) {
                    onMapLoaded.run();
                }
            });
        }

        // After the screen's own setup in the callback of getMapAsync, so that a night style it sets there is
        // the first one loaded.
        private void start() {
            if (started) {
                return;
            }
            started = true;
            loadStyle();
        }

        private void loadStyle() {
            if (!started || owner.destroyed) {
                return;
            }
            String name = styleName(dark);
            owner.updateAttributionContrast("dark".equals(name) || "fiord".equals(name));
            String url = owner.styleUrl(dark);
            if (url.equals(styleUrl)) {
                return;
            }
            styleUrl = url;
            style = null;
            for (OriGramMarker marker : markers) {
                marker.attached = false;
            }
            for (OriGramCircle circle : circles) {
                circle.attached = false;
            }
            map.setStyle(new Style.Builder().fromUri(url), loaded -> {
                if (url.equals(styleUrl)) onStyleLoaded(loaded);
            });
        }

        // A new style has none of the map's own sources, layers and images: they are added again, the circles
        // under the markers, each in the order it was added.
        private void onStyleLoaded(Style loaded) {
            if (owner.destroyed) {
                return;
            }
            style = loaded;
            for (OriGramCircle circle : circles) {
                circle.attach();
            }
            for (OriGramMarker marker : markers) {
                marker.attach();
            }
            updateMyLocation();
        }

        private boolean ready() {
            return style != null && style.isFullyLoaded() && !owner.destroyed;
        }

        private String nextId(String kind) {
            return "origram-" + kind + "-" + (++lastId);
        }

        private void requestRepaint() {
            map.triggerRepaint();
            owner.mapView.invalidate();
            owner.view.invalidate();
        }

        private void onResume() {
            loadStyle();
            updateLocationUpdates();
        }

        private void onPause() {
            updateLocationUpdates();
        }

        private void onDestroy() {
            myLocation = false;
            updateLocationUpdates();
        }

        private boolean onMapClick(org.maplibre.android.geometry.LatLng point) {
            if (onMarkerClick == null || !ready()) {
                return false;
            }
            PointF screen = map.getProjection().toScreenLocation(point);
            for (int i = markers.size() - 1; i >= 0; i--) {
                OriGramMarker marker = markers.get(i);
                if (marker.attached && !map.queryRenderedFeatures(screen, marker.id).isEmpty()) {
                    return onMarkerClick.onClick(marker);
                }
            }
            return false;
        }

        // These style IDs select vector-map appearances, not satellite imagery.
        @Override
        public void setMapType(int mapType) {
            if (isStyleId(mapType)) {
                selectStyle(mapType);
                loadStyle();
            }
        }

        @Override
        public float getMaxZoomLevel() {
            return (float) map.getMaxZoomLevel();
        }

        @Override
        public float getMinZoomLevel() {
            return (float) map.getMinZoomLevel();
        }

        @Override
        public void setMyLocationEnabled(boolean enabled) {
            myLocation = enabled;
            updateMyLocation();
        }

        private static boolean hasLocationPermission(Context context) {
            return context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    || context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        }

        // The location dot and its updates come from the system's location service, only with the permission;
        // without it the map shows no location and nothing is asked.
        @SuppressLint("MissingPermission")
        private void updateMyLocation() {
            if (!ready()) {
                updateLocationUpdates();
                return;
            }
            Context context = owner.view.getContext();
            LocationComponent component = map.getLocationComponent();
            boolean show = myLocation && hasLocationPermission(context);
            try {
                if (show && !component.isLocationComponentActivated()) {
                    if (locationEngine == null) {
                        locationEngine = LocationEngineDefault.INSTANCE.getDefaultLocationEngine(context);
                    }
                    component.activateLocationComponent(LocationComponentActivationOptions.builder(context, style)
                            .locationEngine(locationEngine)
                            .locationEngineRequest(locationRequest)
                            .build());
                }
                if (component.isLocationComponentActivated()) {
                    component.setLocationComponentEnabled(show);
                    if (show) {
                        component.setCameraMode(CameraMode.NONE);
                        component.setRenderMode(RenderMode.NORMAL);
                    }
                }
            } catch (SecurityException e) {
                FileLog.e(e);
            }
            updateLocationUpdates();
        }

        // The screens' own listener gets the updates while the map is on screen.
        @SuppressLint("MissingPermission")
        private void updateLocationUpdates() {
            boolean want = myLocation && onMyLocationChange != null && owner.resumed && !owner.destroyed
                    && locationEngine != null && hasLocationPermission(owner.view.getContext());
            if (want == locationUpdates) {
                return;
            }
            locationUpdates = want;
            if (want) {
                try {
                    // The last known location first, as the screens place their marker by the first one.
                    locationEngine.getLastLocation(locationCallback);
                    locationEngine.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
                } catch (SecurityException e) {
                    locationUpdates = false;
                    FileLog.e(e);
                }
            } else {
                locationEngine.removeLocationUpdates(locationCallback);
            }
        }

        @Override
        public IUISettings getUiSettings() {
            return new OriGramUISettings(map.getUiSettings());
        }

        @Override
        public void setOnCameraMoveStartedListener(OnCameraMoveStartedListener onCameraMoveStartedListener) {
            onCameraMoveStarted = onCameraMoveStartedListener;
        }

        @Override
        public void setOnCameraIdleListener(Runnable callback) {
            onCameraIdle = callback;
        }

        @Override
        public void setOnCameraMoveListener(Runnable callback) {
            onCameraMove = callback;
        }

        @Override
        public CameraPosition getCameraPosition() {
            org.maplibre.android.camera.CameraPosition position = map.getCameraPosition();
            return new CameraPosition(fromMapLibre(position.target), (float) position.zoom);
        }

        // Called once the map has drawn its first full frame of the style.
        @Override
        public void setOnMapLoadedCallback(Runnable callback) {
            onMapLoaded = callback;
            if (rendered && callback != null) {
                callback.run();
            }
        }

        @Override
        public IProjection getProjection() {
            return latLng -> {
                PointF point = map.getProjection().toScreenLocation(toMapLibre(latLng));
                return new Point(Math.round(point.x), Math.round(point.y));
            };
        }

        // The padding moves the camera's centre, not the map: the point under the new centre becomes the
        // target, as the screens expect (ChatAttachAlertLocationLayout, applyMapSpace). The attribution keeps
        // clear of the padding.
        @Override
        public void setPadding(int left, int top, int right, int bottom) {
            View view = owner.mapView;
            if (view.getWidth() > 0 && view.getHeight() > 0) {
                PointF center = new PointF((left + view.getWidth() - right) / 2f, (top + view.getHeight() - bottom) / 2f);
                org.maplibre.android.geometry.LatLng target = map.getProjection().fromScreenLocation(center);
                map.moveCamera(CameraUpdateFactory.newLatLngPadding(target, left, top, right, bottom));
            } else {
                map.moveCamera(CameraUpdateFactory.paddingTo(left, top, right, bottom));
            }
            owner.setAttributionPadding(left, bottom);
        }

        @Override
        public void setMapStyle(IMapStyleOptions style) {
            boolean night = style instanceof OriGramMapStyle && ((OriGramMapStyle) style).dark;
            if (night == dark) {
                return;
            }
            dark = night;
            loadStyle();
        }

        @Override
        public IMarker addMarker(IMarkerOptions markerOptions) {
            OriGramMarker marker = new OriGramMarker(nextId("marker"), (OriGramMarkerOptions) markerOptions);
            markers.add(marker);
            marker.attach();
            return marker;
        }

        @Override
        public ICircle addCircle(ICircleOptions circleOptions) {
            OriGramCircle circle = new OriGramCircle(nextId("circle"), (OriGramCircleOptions) circleOptions);
            circles.add(circle);
            circle.attach();
            return circle;
        }

        @Override
        public void setOnMyLocationChangeListener(Consumer<Location> callback) {
            onMyLocationChange = callback;
            updateLocationUpdates();
        }

        @Override
        public void setOnMarkerClickListener(OnMarkerClickListener markerClickListener) {
            onMarkerClick = markerClickListener;
        }

        @Override
        public void animateCamera(ICameraUpdate update) {
            if (!deferred(update, null)) {
                map.animateCamera(((OriGramCameraUpdate) update).update);
            }
        }

        @Override
        public void animateCamera(ICameraUpdate update, ICancelableCallback callback) {
            if (!deferred(update, callback)) {
                map.animateCamera(((OriGramCameraUpdate) update).update, cancelable(callback));
            }
        }

        @Override
        public void animateCamera(ICameraUpdate update, int duration, ICancelableCallback callback) {
            if (!deferred(update, callback)) {
                map.animateCamera(((OriGramCameraUpdate) update).update, duration, cancelable(callback));
            }
        }

        @Override
        public void moveCamera(ICameraUpdate update) {
            if (!deferred(update, null)) {
                map.moveCamera(((OriGramCameraUpdate) update).update);
            }
        }

        // Bounds are fitted to the map's size. Before the map is laid out they would be fitted to nothing, and
        // the screens move to them as soon as they have their markers (LocationActivity 2518-2524), so the
        // camera keeps them and moves there at the first layout with a size; a later camera move replaces them.
        // An animation put off this way is cancelled for its callback.
        private boolean deferred(ICameraUpdate update, ICancelableCallback callback) {
            OriGramCameraUpdate camera = (OriGramCameraUpdate) update;
            View view = owner.mapView;
            if (camera.bounds && (view.getWidth() == 0 || view.getHeight() == 0)) {
                pendingBounds = camera.update;
                if (callback != null) {
                    callback.onCancel();
                }
                return true;
            }
            pendingBounds = null;
            return false;
        }

        private void onLayout() {
            View view = owner.mapView;
            if (pendingBounds != null && view.getWidth() > 0 && view.getHeight() > 0 && !owner.destroyed) {
                CameraUpdate update = pendingBounds;
                pendingBounds = null;
                map.moveCamera(update);
            }
        }

        private static MapLibreMap.CancelableCallback cancelable(ICancelableCallback callback) {
            return callback == null ? null : new MapLibreMap.CancelableCallback() {
                @Override
                public void onCancel() {
                    callback.onCancel();
                }

                @Override
                public void onFinish() {
                    callback.onFinish();
                }
            };
        }

        // A marker is a source with its point and a symbol layer of its own, so that it is drawn over the
        // markers added before it; its icon is an image of the style under the same id.
        public final class OriGramMarker implements IMarker {
            private final String id;
            private Object tag;
            private LatLng position;
            private Bitmap icon;
            private float anchorU;
            private float anchorV;
            private boolean flat;
            private float rotation;
            private boolean attached;
            private boolean removed;

            private OriGramMarker(String id, OriGramMarkerOptions options) {
                this.id = id;
                position = options.position == null ? new LatLng(0, 0) : options.position;
                icon = options.icon;
                anchorU = options.anchorU;
                anchorV = options.anchorV;
                flat = options.flat;
            }

            private void attach() {
                if (removed || attached || icon == null || icon.isRecycled() || !ready()) {
                    return;
                }
                style.addImage(id, icon);
                style.addSource(new GeoJsonSource(id, toPoint(position)));
                SymbolLayer layer = new SymbolLayer(id, id);
                layer.setProperties(properties());
                style.addLayer(layer);
                attached = true;
            }

            private PropertyValue<?>[] properties() {
                float ratio = icon.getDensity() / 160f;
                String alignment = flat ? Property.ICON_ROTATION_ALIGNMENT_MAP : Property.ICON_ROTATION_ALIGNMENT_VIEWPORT;
                return new PropertyValue<?>[]{
                        PropertyFactory.iconImage(id),
                        PropertyFactory.iconAllowOverlap(true),
                        PropertyFactory.iconIgnorePlacement(true),
                        PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                        PropertyFactory.iconOffset(new Float[]{(0.5f - anchorU) * icon.getWidth() / ratio, (0.5f - anchorV) * icon.getHeight() / ratio}),
                        PropertyFactory.iconRotate(rotation),
                        PropertyFactory.iconRotationAlignment(alignment),
                        PropertyFactory.iconPitchAlignment(flat ? Property.ICON_PITCH_ALIGNMENT_MAP : Property.ICON_PITCH_ALIGNMENT_VIEWPORT),
                };
            }

            private void updateLayer() {
                if (!attached || !ready()) {
                    return;
                }
                SymbolLayer layer = style.getLayerAs(id);
                if (layer != null) {
                    layer.setProperties(properties());
                }
            }

            @Override
            public Object getTag() {
                return tag;
            }

            @Override
            public void setTag(Object tag) {
                this.tag = tag;
            }

            @Override
            public LatLng getPosition() {
                return position;
            }

            @Override
            public void setPosition(LatLng latLng) {
                position = latLng;
                if (!attached || !ready()) {
                    return;
                }
                GeoJsonSource source = style.getSourceAs(id);
                if (source != null) {
                    source.setGeoJson(toPoint(latLng));
                }
            }

            @Override
            public void setRotation(float rotation) {
                this.rotation = rotation;
                updateLayer();
            }

            @Override
            public void setIcon(Bitmap bitmap) {
                if (bitmap == null || bitmap.isRecycled()) {
                    return;
                }
                icon = screenBitmap(bitmap);
                if (!attached) {
                    attach();
                    return;
                }
                if (ready()) {
                    style.addImage(id, icon);
                    updateLayer();
                }
            }

            @Override
            public void setIcon(int resId) {
                Bitmap bitmap = BitmapFactory.decodeResource(ApplicationLoader.applicationContext.getResources(), resId);
                if (bitmap != null) {
                    setIcon(bitmap);
                }
            }

            @Override
            public void remove() {
                if (removed) {
                    return;
                }
                removed = true;
                markers.remove(this);
                if (attached && ready()) {
                    style.removeLayer(id);
                    style.removeSource(id);
                    style.removeImage(id);
                }
                attached = false;
            }
        }

        // A circle is a polygon of its points on the sphere, filled by one layer and outlined by another.
        public final class OriGramCircle implements ICircle {
            private final String id;
            private LatLng center;
            private double radius;
            private int strokeColor;
            private int fillColor;
            private int strokeWidth;
            private Float[] dashes;
            private boolean attached;
            private boolean removed;

            private OriGramCircle(String id, OriGramCircleOptions options) {
                this.id = id;
                center = options.center == null ? new LatLng(0, 0) : options.center;
                radius = options.radius;
                strokeColor = options.strokeColor;
                fillColor = options.fillColor;
                strokeWidth = options.strokeWidth;
                dashes = dashArray(options.pattern, strokeWidth);
            }

            private String fillId() {
                return id + "-fill";
            }

            private String lineId() {
                return id + "-line";
            }

            private void attach() {
                if (removed || attached || !ready()) {
                    return;
                }
                style.addSource(new GeoJsonSource(id, circlePolygon(center, radius)));
                FillLayer fill = new FillLayer(fillId(), id);
                fill.setProperties(PropertyFactory.fillColor(fillColor));
                LineLayer line = new LineLayer(lineId(), id);
                line.setProperties(lineProperties());
                String below = firstMarkerLayer();
                if (below == null) {
                    style.addLayer(fill);
                    style.addLayer(line);
                } else {
                    style.addLayerBelow(fill, below);
                    style.addLayerBelow(line, below);
                }
                attached = true;
            }

            private String firstMarkerLayer() {
                for (OriGramMarker marker : markers) {
                    if (marker.attached) {
                        return marker.id;
                    }
                }
                return null;
            }

            private PropertyValue<?>[] lineProperties() {
                float density = ApplicationLoader.applicationContext.getResources().getDisplayMetrics().density;
                ArrayList<PropertyValue<?>> out = new ArrayList<>();
                out.add(PropertyFactory.lineColor(strokeColor));
                out.add(PropertyFactory.lineWidth(strokeWidth / density));
                if (dashes != null) {
                    out.add(PropertyFactory.lineDasharray(dashes));
                }
                return out.toArray(new PropertyValue<?>[0]);
            }

            private void updateShape() {
                if (!attached || !ready()) {
                    return;
                }
                GeoJsonSource source = style.getSourceAs(id);
                if (source != null) {
                    source.setGeoJson(circlePolygon(center, radius));
                }
            }

            @Override
            public void setStrokeColor(int color) {
                strokeColor = color;
                if (attached && ready()) {
                    LineLayer line = style.getLayerAs(lineId());
                    if (line != null) {
                        line.setProperties(lineProperties());
                    }
                }
            }

            @Override
            public void setFillColor(int color) {
                fillColor = color;
                if (attached && ready()) {
                    FillLayer fill = style.getLayerAs(fillId());
                    if (fill != null) {
                        fill.setProperties(PropertyFactory.fillColor(color));
                    }
                }
            }

            @Override
            public void setRadius(double radius) {
                this.radius = radius;
                updateShape();
            }

            @Override
            public double getRadius() {
                return radius;
            }

            @Override
            public void setCenter(LatLng latLng) {
                center = latLng;
                updateShape();
            }

            @Override
            public void remove() {
                if (removed) {
                    return;
                }
                removed = true;
                circles.remove(this);
                if (attached && ready()) {
                    style.removeLayer(lineId());
                    style.removeLayer(fillId());
                    style.removeSource(id);
                }
                attached = false;
            }
        }
    }

    // A stroke pattern of dashes and gaps in pixels as MapLibre's dash array: lengths in line widths, starting
    // with a dash, in pairs.
    private static Float[] dashArray(List<PatternItem> pattern, int strokeWidth) {
        if (pattern == null || pattern.isEmpty() || strokeWidth <= 0) {
            return null;
        }
        ArrayList<Float> out = new ArrayList<>();
        for (PatternItem item : pattern) {
            boolean dash = item instanceof PatternItem.Dash;
            if (!dash && !(item instanceof PatternItem.Gap)) {
                continue;
            }
            int length = dash ? ((PatternItem.Dash) item).length : ((PatternItem.Gap) item).length;
            if (out.size() % 2 == (dash ? 1 : 0)) {
                out.add(0f);
            }
            out.add(length / (float) strokeWidth);
        }
        if (out.size() % 2 == 1) {
            out.add(0f);
        }
        return out.isEmpty() ? null : out.toArray(new Float[0]);
    }

    public final static class OriGramUISettings implements IUISettings {
        private final UiSettings uiSettings;

        private OriGramUISettings(UiSettings settings) {
            uiSettings = settings;
        }

        // MapLibre draws no zoom buttons and no location button.
        @Override
        public void setZoomControlsEnabled(boolean enabled) {
        }

        @Override
        public void setMyLocationButtonEnabled(boolean enabled) {
        }

        @Override
        public void setCompassEnabled(boolean enabled) {
            uiSettings.setCompassEnabled(enabled);
        }
    }

    // A marker without an anchor stands on the middle of its bottom edge, as a pin does.
    public final static class OriGramMarkerOptions implements IMarkerOptions {
        private LatLng position;
        private Bitmap icon;
        private float anchorU = 0.5f;
        private float anchorV = 1f;
        private boolean flat;

        private OriGramMarkerOptions() {
        }

        @Override
        public IMarkerOptions position(LatLng latLng) {
            position = latLng;
            return this;
        }

        @Override
        public IMarkerOptions icon(Bitmap bitmap) {
            if (bitmap != null && !bitmap.isRecycled()) {
                icon = screenBitmap(bitmap);
            }
            return this;
        }

        @Override
        public IMarkerOptions icon(int resId) {
            Bitmap bitmap = BitmapFactory.decodeResource(ApplicationLoader.applicationContext.getResources(), resId);
            if (bitmap != null) {
                icon = screenBitmap(bitmap);
            }
            return this;
        }

        @Override
        public IMarkerOptions anchor(float lat, float lng) {
            anchorU = lat;
            anchorV = lng;
            return this;
        }

        // The screens give no marker a title or a snippet to show: MapLibre's layers have no info windows.
        @Override
        public IMarkerOptions title(String title) {
            return this;
        }

        @Override
        public IMarkerOptions snippet(String snippet) {
            return this;
        }

        @Override
        public IMarkerOptions flat(boolean flat) {
            this.flat = flat;
            return this;
        }
    }

    // The screens set every property of their circles; these are only the values of a circle that sets none.
    public final static class OriGramCircleOptions implements ICircleOptions {
        private LatLng center;
        private double radius;
        private int strokeColor = Color.BLACK;
        private int fillColor = Color.TRANSPARENT;
        private int strokeWidth = 10;
        private List<PatternItem> pattern;

        private OriGramCircleOptions() {
        }

        @Override
        public ICircleOptions center(LatLng latLng) {
            center = latLng;
            return this;
        }

        @Override
        public ICircleOptions radius(double radius) {
            this.radius = radius;
            return this;
        }

        @Override
        public ICircleOptions strokeColor(int color) {
            strokeColor = color;
            return this;
        }

        @Override
        public ICircleOptions fillColor(int color) {
            fillColor = color;
            return this;
        }

        @Override
        public ICircleOptions strokePattern(List<PatternItem> patternItems) {
            pattern = patternItems == null ? null : new ArrayList<>(patternItems);
            return this;
        }

        @Override
        public ICircleOptions strokeWidth(int width) {
            strokeWidth = width;
            return this;
        }
    }

    // The bounds of the points included by their smallest and largest latitude and longitude (not across the
    // 180th meridian); one point is bounds of no size.
    public final static class OriGramLatLngBoundsBuilder implements ILatLngBoundsBuilder {
        private double north = -90, south = 90, east = -Double.MAX_VALUE, west = Double.MAX_VALUE;
        private boolean empty = true;

        private OriGramLatLngBoundsBuilder() {
        }

        @Override
        public ILatLngBoundsBuilder include(LatLng latLng) {
            north = Math.max(north, latLng.latitude);
            south = Math.min(south, latLng.latitude);
            east = Math.max(east, latLng.longitude);
            west = Math.min(west, latLng.longitude);
            empty = false;
            return this;
        }

        @Override
        public ILatLngBounds build() {
            if (empty) {
                throw new IllegalStateException("no included points");
            }
            return new OriGramLatLngBounds(LatLngBounds.from(north, east, south, west));
        }
    }

    public final static class OriGramLatLngBounds implements ILatLngBounds {
        private final LatLngBounds bounds;

        private OriGramLatLngBounds(LatLngBounds bounds) {
            this.bounds = bounds;
        }

        @Override
        public LatLng getCenter() {
            return fromMapLibre(bounds.getCenter());
        }
    }

    public final static class OriGramCameraUpdate implements ICameraUpdate {
        private final CameraUpdate update;
        private final boolean bounds;

        private OriGramCameraUpdate(CameraUpdate update, boolean bounds) {
            this.update = update;
            this.bounds = bounds;
        }
    }

    public final static class OriGramMapStyle implements IMapStyleOptions {
        private final boolean dark;

        private OriGramMapStyle(boolean dark) {
            this.dark = dark;
        }
    }
}
