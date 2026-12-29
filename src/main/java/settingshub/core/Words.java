package settingshub.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Small text helpers for comparing setting names: lower case, no punctuation, no plural s. */
public final class Words {
	private Words() {}

	/** Words that say nothing about what a setting is about. */
	private static final Set<String> FILLER = Set.of(
			"the", "a", "an", "of", "to", "in", "on", "for", "and", "or", "with", "when", "while", "your", "you",
			"is", "it", "this", "that", "from", "at", "by", "be", "as", "if", "into", "all", "any",
			"enable", "enabled", "show", "display", "toggle", "use", "feature", "features", "setting", "settings", "option", "options");

	/** "Solve Ice-Fill Puzzles!" becomes ["solve", "ice", "fill", "puzzle"]. */
	public static List<String> tokens(String text) {
		List<String> out = new ArrayList<>();
		if (text == null) return out;
		// By hand, not with a regex: this runs for every name and description each time the menu opens
		String lower = text.toLowerCase(Locale.ROOT);
		int start = -1;
		for (int i = 0; i <= lower.length(); i++) {
			char c = i < lower.length() ? lower.charAt(i) : ' ';
			if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9') {
				if (start < 0) start = i;
			} else if (start >= 0) {
				out.add(stem(lower.substring(start, i)));
				start = -1;
			}
		}
		return out;
	}

	/** Drops a plural ending so "puzzles" matches "puzzle" and "bodies" matches "body". */
	public static String stem(String word) {
		if (word.length() > 4 && word.endsWith("ies")) return word.substring(0, word.length() - 3) + "y";
		if (word.length() > 3 && word.endsWith("s") && !word.endsWith("ss") && !word.endsWith("us")) {
			return word.substring(0, word.length() - 1);
		}
		return word;
	}

	/** The tokens that carry meaning, as one string: "Enable Powder Mining Tracker" becomes "powder mining tracker". */
	public static String key(String text) {
		StringBuilder out = new StringBuilder();
		for (String token : tokens(text)) {
			if (FILLER.contains(token)) continue;
			if (out.length() > 0) out.append(' ');
			out.append(token);
		}
		return out.toString();
	}

	public static boolean isFiller(String token) {
		return FILLER.contains(token);
	}

	/** True if the two share a word of four or more letters that isn't filler. */
	public static boolean shareWord(String a, String b) {
		List<String> left = tokens(a);
		for (String token : tokens(b)) {
			if (token.length() >= 4 && !FILLER.contains(token) && left.contains(token)) return true;
		}
		return false;
	}

	/** Whether {@code phrase} (already tokenized) appears in {@code text} as consecutive tokens. */
	public static boolean containsPhrase(List<String> text, List<String> phrase) {
		if (phrase.isEmpty() || phrase.size() > text.size()) return false;
		outer:
		for (int i = 0; i + phrase.size() <= text.size(); i++) {
			for (int j = 0; j < phrase.size(); j++) {
				if (!text.get(i + j).equals(phrase.get(j))) continue outer;
			}
			return true;
		}
		return false;
	}
}
