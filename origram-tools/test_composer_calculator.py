"""Run the real composer calculator using only the local JDK (no Android SDK)."""
from pathlib import Path
import subprocess
import tempfile
import unittest

SOURCE = Path(__file__).resolve().parents[1] / "TMessagesProj/src/main/java/org/telegram/ui/Components/OriGramComposerCalculator.java"

HARNESS = r'''
package org.telegram.ui.Components;
import java.util.Objects;
public class CalculatorTest {
    private static void check(String expression, String expected) {
        String actual = OriGramComposerCalculator.evaluate(expression);
        if (!Objects.equals(expected, actual))
            throw new AssertionError(expression + ": expected " + expected + ", got " + actual);
    }
    public static void main(String[] args) {
        check("2 + 2 * 5", "12");
        check("(25 + 15) / 2", "20");
        check("1500 * 20%", "300");
        check("2^10", "1024");
        check("-2^2", "-4");
        check("2^-2", "0.25");
        check("1,5 × 2 =", "3");
        check("5 км в м", "5000 m");
        check("32 °F в °C", "0 °C");
        check("2 GiB в MiB", "2048 MiB");
        check("1 GB to MB", "1000 MB");
        check("1 m² to cm²", "10000 cm²");
        check("1 kg to m", null);
        check("1 Mb to MB", null);
        check("-1 K to °C", null);
        check("1 / 0", null);
        check("42", null);
        check("hello", null);
        check("2+2\n", null);
        check("2^13", null);
        check("1+" + new String(new char[256]).replace('\0', '1'), null);
        check("((((((((((((((((((((((1+2))))))))))))))))))))))", null);
    }
}
'''

class ComposerCalculatorTest(unittest.TestCase):
    def test_native_parser(self):
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp)
            harness = directory / "CalculatorTest.java"
            harness.write_text(HARNESS, encoding="utf-8")
            subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(SOURCE), str(harness)], check=True)
            subprocess.run(["java", "-cp", tmp, "org.telegram.ui.Components.CalculatorTest"], check=True)

if __name__ == "__main__":
    unittest.main()
