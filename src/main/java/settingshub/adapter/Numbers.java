package settingshub.adapter;

import java.util.regex.Pattern;

/** Converting the hub's doubles back into whatever number type a setting really holds. */
final class Numbers {
	private Numbers() {}

	/** @param like a value of the target type (the setting's current value), or a Class */
	static Object convert(double value, Object like) {
		Class<?> type = like instanceof Class<?> c ? c : like == null ? Double.class : like.getClass();
		if (type == Integer.class || type == int.class) return (int) Math.clamp(Math.round(value), Integer.MIN_VALUE, Integer.MAX_VALUE);
		if (type == Long.class || type == long.class) return Math.round(value);
		if (type == Float.class || type == float.class) return (float) value;
		if (type == Short.class || type == short.class) return (short) Math.clamp(Math.round(value), Short.MIN_VALUE, Short.MAX_VALUE);
		if (type == Byte.class || type == byte.class) return (byte) Math.clamp(Math.round(value), Byte.MIN_VALUE, Byte.MAX_VALUE);
		return value;
	}

	static boolean isInteger(Class<?> type) {
		return type == int.class || type == Integer.class || type == long.class || type == Long.class
				|| type == short.class || type == Short.class || type == byte.class || type == Byte.class;
	}

	static boolean isNumber(Class<?> type) {
		return isInteger(type) || type == float.class || type == Float.class || type == double.class || type == Double.class;
	}

	/** A number the way a player would type it: 1 instead of 1.0, and never 1.0E7. */
	static String plain(Object number) {
		if (!(number instanceof Number value)) return number == null ? "" : String.valueOf(number);
		double d = value.doubleValue();
		if (Double.isNaN(d) || Double.isInfinite(d)) return value.toString();
		return new java.math.BigDecimal(value.toString()).stripTrailingZeros().toPlainString();
	}

	/** What a player can type for a number. Java would also take "NaN", "1d" and "0x1p3". */
	private static final Pattern TYPED = Pattern.compile("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d{1,3})?");

	/** Parses text as the given number type, null if it isn't one or doesn't fit in it. */
	static Object parse(String text, Class<?> type) {
		String typed = text.trim().replace(",", "");
		if (!TYPED.matcher(typed).matches()) return null;
		try {
			if (type == int.class || type == Integer.class) return Integer.parseInt(typed);
			if (type == long.class || type == Long.class) return Long.parseLong(typed);
			if (type == short.class || type == Short.class) return Short.parseShort(typed);
			if (type == byte.class || type == Byte.class) return Byte.parseByte(typed);
			if (type == float.class || type == Float.class) {
				float f = Float.parseFloat(typed);
				return Float.isInfinite(f) ? null : f;
			}
			double d = Double.parseDouble(typed);
			return Double.isInfinite(d) ? null : d;
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
