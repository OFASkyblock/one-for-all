package settingshub.core;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Turns one mod's flat list of settings into features: one main switch each, with the settings
 * that belong to it as its options.
 *
 * What it goes by, strongest first:
 * <ul>
 * <li>an explicit parent from the adapter (SBO says which setting each one depends on);</li>
 * <li>a group of options (a SkyHanni accordion, a YACL group, an Odin module) that has a main
 *     switch: named "Enabled", named after the group, or the only switch the mod marked as one;</li>
 * <li>a page of the mod's menu that starts with such a switch;</li>
 * <li>otherwise every switch stands on its own, and a non-switch setting right after a switch with
 *     a word in common is taken as its option.</li>
 * </ul>
 * A group with no main switch is usually just a heading, and the switches in it become features on
 * their own. Skyblocker's "Crystal Hollows" group holds several unrelated features, for example.
 * Three kinds of group do stay together as one card without a switch:
 * <ul>
 * <li>one with nothing in it that switches a feature on (ten speeds, one per crop);</li>
 * <li>one that starts with a choice named after it (Skyblocker's "Slot Text": Enabled, Hold, Off);</li>
 * <li>one of several built the same way (SkyOcean's custom buttons, each with an item and a command).</li>
 * </ul>
 */
public final class Featurizer {
	private Featurizer() {}

	private static final Set<String> MASTER_NAMES = Set.of(
			"enabled", "enable", "toggle", "active", "on", "show", "enable feature", "enable this", "enabled?", "turn on");

	/** One level of the mod's menu: a category, or a group inside one. */
	private static final class Node {
		final String name;
		final boolean isGroup;
		final List<String> category;
		final List<String> group;
		final List<Setting> direct = new ArrayList<>();
		final Map<String, Node> children = new LinkedHashMap<>();

		Node(String name, boolean isGroup, List<String> category, List<String> group) {
			this.name = name;
			this.isGroup = isGroup;
			this.category = category;
			this.group = group;
		}

		void collect(List<Setting> out) {
			out.addAll(direct);
			for (Node child : children.values()) child.collect(out);
		}

		/** Built the same way as another group next to it, so the names in it say nothing on their own. */
		boolean repeated;

		void markRepeated() {
			List<Node> groups = new ArrayList<>(children.values());
			List<Set<String>> names = new ArrayList<>();
			if (groups.size() > 1) for (Node group : groups) names.add(group.names());
			for (int i = 0; i < groups.size(); i++) {
				for (int j = i + 1; j < groups.size(); j++) {
					if (!alike(names.get(i), names.get(j))) continue;
					groups.get(i).repeated = true;
					groups.get(j).repeated = true;
				}
			}
			for (Node child : groups) child.markRepeated();
		}

		private static boolean alike(Set<String> left, Set<String> right) {
			Set<String> both = new LinkedHashSet<>(left);
			both.retainAll(right);
			return both.size() >= 2 && both.size() * 2 >= Math.max(left.size(), right.size());
		}

		private Set<String> names() {
			List<Setting> all = new ArrayList<>();
			collect(all);
			Set<String> out = new LinkedHashSet<>();
			// "Enabled" is in every group there is
			for (Setting s : all) if (!isMasterName(s.name, name)) out.add(s.name.toLowerCase(Locale.ROOT));
			return out;
		}
	}

	public static List<Impl> build(ModEntry mod) {
		List<Impl> out = new ArrayList<>();
		Map<Setting, Impl> owner = new IdentityHashMap<>();
		boolean marksPrimaries = false;
		for (Setting s : mod.settings) marksPrimaries |= s.primary;

		// The menu as a tree: each distinct category, then nested groups inside it
		Map<List<String>, Node> categories = new LinkedHashMap<>();
		List<Setting> withParent = new ArrayList<>();
		for (Setting s : mod.settings) {
			if (s.parent != null) {
				withParent.add(s);
				continue;
			}
			Node node = categories.computeIfAbsent(s.category,
					c -> new Node(c.isEmpty() ? "" : c.get(c.size() - 1), false, c, List.of()));
			for (int i = 0; i < s.group.size(); i++) {
				String part = s.group.get(i);
				List<String> path = s.group.subList(0, i + 1);
				Node parent = node;
				node = parent.children.computeIfAbsent(part, p -> new Node(part, true, s.category, List.copyOf(path)));
			}
			node.direct.add(s);
		}

		// SBO has one switch for a whole page, and on that page the same switch again
		Map<Node, Setting> pageSwitch = new IdentityHashMap<>();
		for (Node node : categories.values()) {
			for (Setting s : List.copyOf(node.direct)) {
				if (s.kind != Setting.Kind.TOGGLE || s.name.isEmpty()) continue;
				List<String> path = new ArrayList<>(s.category);
				path.add(s.name);
				Node page = categories.get(path);
				if (page == null || page == node || pageSwitch.containsKey(page)) continue;
				if (page.direct.stream().noneMatch(o -> o.name.equalsIgnoreCase(s.name))) continue;
				pageSwitch.put(page, s);
				node.direct.remove(s);
			}
		}

		for (Node node : categories.values()) {
			node.markRepeated();
			Setting above = pageSwitch.get(node);
			if (above == null) process(mod, node, null, marksPrimaries, out, owner);
			else card(node, new Impl(mod, node.name, above, null, node.category, node.group), out, owner);
		}

		// Settings the mod tied to another one go with that one's feature
		for (Setting s : withParent) {
			Setting root = s.parent;
			int guard = 0;
			while (root.parent != null && guard++ < 20) root = root.parent;
			Impl impl = owner.get(root);
			if (impl != null) {
				impl.options.add(s);
				owner.put(s, impl);
			} else {
				Impl alone = alone(mod, s, null);
				out.add(alone);
				owner.put(s, alone);
			}
		}

		for (Impl impl : out) {
			impl.place = Topics.classify(mod.id, impl.category, impl.group, impl.title, impl.description);
		}
		return out;
	}

	private static void process(ModEntry mod, Node node, String parentTitle, boolean marksPrimaries,
								List<Impl> out, Map<Setting, Impl> owner) {
		String title = node.isGroup ? groupTitle(node.name, parentTitle) : null;
		Setting master = node.isGroup ? master(node, marksPrimaries) : pageMaster(node, marksPrimaries);
		if (master != null) {
			if (!node.isGroup) title = node.name;
			card(node, new Impl(mod, title, master, null, node.category, node.group), out, owner);
			return;
		}
		if (node.isGroup && staysTogether(node, marksPrimaries)) {
			card(node, new Impl(mod, title, null, leadingChoice(node), node.category, node.group), out, owner);
			return;
		}
		loose(mod, node, title, marksPrimaries, out, owner);
		for (Node child : node.children.values()) {
			process(mod, child, node.isGroup ? title : null, marksPrimaries, out, owner);
		}
	}

	/** Everything in the group becomes this one card's options. */
	private static void card(Node node, Impl impl, List<Impl> out, Map<Setting, Impl> owner) {
		List<Setting> all = new ArrayList<>();
		node.collect(all);
		for (Setting s : all) {
			if (s == impl.toggle || s == impl.single) continue;
			impl.options.add(s);
			// Options in a nested group are shown under that group's name
			if (s.group.size() > node.group.size()) {
				impl.sections.put(s, String.join(" > ", s.group.subList(node.group.size(), s.group.size())));
			}
		}
		if (impl.description.isEmpty() && impl.toggle != null) impl.description = firstDescription(all);
		out.add(impl);
		if (impl.toggle != null) owner.put(impl.toggle, impl);
		for (Setting s : all) owner.put(s, impl);
	}

	/** Whether a group without a main switch is still one thing, see the top of this file. */
	private static boolean staysTogether(Node node, boolean marksPrimaries) {
		List<Setting> all = new ArrayList<>();
		node.collect(all);
		if (all.size() < 2) return false;
		if (node.repeated || leadingChoice(node) != null) return true;
		for (Setting s : all) if (s.kind == Setting.Kind.TOGGLE && (s.primary || !marksPrimaries)) return false;
		return true;
	}

	/** A group's first setting, when it's a choice named after the group. */
	private static Setting leadingChoice(Node node) {
		if (node.direct.isEmpty()) return null;
		Setting first = node.direct.get(0);
		return first.kind == Setting.Kind.CYCLE && isMasterName(first.name, node.name) ? first : null;
	}

	/** Settings that aren't inside a feature's group: each switch is a feature, the rest attach or stand alone. */
	private static void loose(ModEntry mod, Node node, String context, boolean marksPrimaries,
							  List<Impl> out, Map<Setting, Impl> owner) {
		Impl last = null;
		for (Setting s : node.direct) {
			boolean isSwitch = s.kind == Setting.Kind.TOGGLE;
			boolean featureSwitch = isSwitch && (s.primary || !marksPrimaries || isMasterName(s.name, context));
			if (featureSwitch) {
				last = new Impl(mod, title(s, context), s, null, node.category, node.group);
				out.add(last);
				owner.put(s, last);
			} else if (last != null && related(s, last)) {
				last.options.add(s);
				owner.put(s, last);
			} else if (isSwitch) {
				last = new Impl(mod, title(s, context), s, null, node.category, node.group);
				out.add(last);
				owner.put(s, last);
			} else {
				Impl alone = alone(mod, s, context);
				out.add(alone);
				owner.put(s, alone);
			}
		}
	}

	private static Impl alone(ModEntry mod, Setting s, String context) {
		return new Impl(mod, title(s, context), null, s, s.category, s.group);
	}

	/**
	 * A whole page of the mod's menu can be one feature: SkyHanni's Tunnel Maps page starts with
	 * "Enable" and the rest of it is options. Null when the page doesn't start with such a switch.
	 */
	private static Setting pageMaster(Node node, boolean marksPrimaries) {
		if (node.name.isEmpty() || node.direct.isEmpty()) return null;
		Setting first = node.direct.get(0);
		if (first.kind != Setting.Kind.TOGGLE || (marksPrimaries && !first.primary)) return null;
		return isMasterName(first.name, node.name) ? first : null;
	}

	/** The group's main switch, or null if it has none. */
	private static Setting master(Node node, boolean marksPrimaries) {
		List<Setting> switches = new ArrayList<>();
		for (Setting s : node.direct) if (s.kind == Setting.Kind.TOGGLE) switches.add(s);
		if (switches.isEmpty()) return null;
		for (Setting s : switches) {
			if (isMasterName(s.name, node.name)) return s;
		}
		Setting first = node.direct.get(0);
		if (marksPrimaries) {
			// The only switch the mod marked as a feature switch, sitting first, in a group with no subgroups
			List<Setting> marked = new ArrayList<>();
			for (Setting s : switches) if (s.primary) marked.add(s);
			if (marked.size() == 1 && marked.get(0) == first && node.children.isEmpty()) return first;
			return null;
		}
		// Mods that don't mark switches: a first switch whose name is about the group
		if (first.kind == Setting.Kind.TOGGLE && (Words.shareWord(first.name, node.name) || switches.size() == 1)) return first;
		return null;
	}

	static boolean isMasterName(String name, String groupName) {
		String n = name.toLowerCase(Locale.ROOT).trim();
		if (MASTER_NAMES.contains(n)) return true;
		if (groupName == null || groupName.isEmpty()) return false;
		String key = Words.key(name);
		String groupKey = Words.key(groupName);
		return !key.isEmpty() && key.equals(groupKey);
	}

	private static boolean related(Setting s, Impl impl) {
		return Words.shareWord(s.name, impl.title) || (impl.toggle != null && Words.shareWord(s.name, impl.toggle.name));
	}

	/** "Enabled" says nothing on its own, so a lone switch named that takes its group's name. */
	private static String title(Setting s, String context) {
		String name = s.name;
		String lower = name.toLowerCase(Locale.ROOT);
		if (context != null && (MASTER_NAMES.contains(lower) || Words.key(name).isEmpty())) return context;
		if (lower.startsWith("enable ") && name.substring(7).trim().split(" ").length >= 2) return capitalize(name.substring(7).trim());
		return name;
	}

	/** A one-word group inside another ("Beacon" in "Dark Monolith") is named with its parent. */
	private static String groupTitle(String name, String parentTitle) {
		if (parentTitle != null && name.trim().split("\\s+").length == 1) return parentTitle + ": " + name;
		return name;
	}

	private static String firstDescription(List<Setting> settings) {
		for (Setting s : settings) if (!s.description.isEmpty()) return s.description;
		return "";
	}

	private static String capitalize(String text) {
		return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
	}
}
