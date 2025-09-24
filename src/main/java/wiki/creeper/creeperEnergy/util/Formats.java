package wiki.creeper.creeperEnergy.util;

import java.text.DecimalFormat;
import java.util.Locale;

public final class Formats {
    private static final ThreadLocal<DecimalFormat> ONE_DECIMAL = ThreadLocal.withInitial(() -> (DecimalFormat) DecimalFormat.getInstance(Locale.US));

    private Formats() {
    }

    public static String oneDecimal(double value) {
        DecimalFormat format = ONE_DECIMAL.get();
        format.applyPattern("0.0");
        return format.format(value);
    }
}
