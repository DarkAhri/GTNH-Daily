package dev.ahri.gtnhdaily;

import static dev.ahri.gtnhdaily.Feed.*;

import android.content.*;
import java.util.*;
import java.util.regex.*;

final class Brief {
  static final String[] CATEGORIES = {"修复", "新增", "优化", "调整", "前瞻"};
  static final String[] DEFAULT_REPOS = {
    "GT5-Unofficial",
    "Applied-Energistics-2-NH",
    "ForestryMC",
    "GTNHLib",
    "Angelica",
    "NotEnoughItems",
    "GT-New-Horizons-Modpack",
    "Hodgepodge",
    "OpenComputers",
    "GTNH-Translations"
  };
  static final Map<String, String> ALIASES = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

  static {
    ALIASES.put(DEFAULT_REPOS[0], "GT5U · 格雷科技");
    ALIASES.put(DEFAULT_REPOS[1], "AE2 · 应用能源");
    ALIASES.put(DEFAULT_REPOS[2], "Forestry · 林业");
    ALIASES.put(DEFAULT_REPOS[5], "NEI");
    ALIASES.put(DEFAULT_REPOS[6], "GTNH 整合包");
  }

  static String mod(Item x) {
    if (x.type == 4) return "Discord";
    if (x.url.startsWith("https://github.com/GTNewHorizons/") && x.url.contains("/pull/"))
      return x.url.split("/")[4];
    int i = x.tag.indexOf(" · ");
    return i < 0 ? x.tag : x.tag.substring(i + 3);
  }

  static String label(String repo) {
    String s = ALIASES.get(repo);
    return s == null ? repo : s;
  }

  static String key(Item x) {
    return x.type == 4 ? x.url + "@" + x.time : x.url;
  }

  static final Pattern FIX =
      Pattern.compile(
          "(?i)\\b(fix(es|ed|ing)?|bug(s|fix)?|crash(es)?|memory"
              + " leaks?|correct(ed)?|regression|prevent)\\b|修复|修正|崩溃|泄漏");
  static final Pattern ADD =
      Pattern.compile(
          "(?i)\\b(add(s|ed|ing)?|new|feat(ure)?|implement(s|ed)?|introduce|allow|support)\\b|新增|添加|引入");
  static final Pattern OPT =
      Pattern.compile(
          "(?i)\\b(improv(e|ed|ements?)|optimi[sz]\\w*|faster|speed"
              + " up|performance|reduce|cache|simplify|efficient)\\b|优化|改进|加速");

  static int category(Item x) {
    if (x.type == 4) return 4;
    String s = x.detail + " " + x.title;
    if (FIX.matcher(s).find()) return 0;
    if (OPT.matcher(s).find()) return 2;
    if (ADD.matcher(s).find()) return 1;
    return 3;
  }

  static String heading(Item x) {
    if (x.title.equals(Chinese.PENDING) || x.title.isEmpty()) return x.detail;
    return x.title;
  }

  static String searchable(Item x) {
    return (label(mod(x)) + " " + x.tag + " " + x.title + " " + x.detail + " " + x.url)
        .toLowerCase(Locale.ROOT);
  }

  static List<String> terms(String text) {
    List<String> result = new ArrayList<>();
    for (String k : text.toLowerCase(Locale.ROOT).split("[,，、;；\\n]+"))
      if (!k.trim().isEmpty()) result.add(k.trim());
    return result;
  }

  final Set<String> mods, read;
  final List<String> words;

  Brief(SharedPreferences p) {
    mods = p.getStringSet("mods", Collections.emptySet());
    words = terms(p.getString("keywords", ""));
    read = p.getStringSet("read", Collections.emptySet());
  }

  boolean match(Item x) {
    if (words.isEmpty()) return false;
    String text = searchable(x);
    for (String word : words) if (text.contains(word)) return true;
    return false;
  }

  boolean accept(Item x) {
    return x.type == 4 || mods.isEmpty() || mods.contains(mod(x)) || match(x);
  }

  void prioritize(List<Item> rows) {
    rows.sort(
        Comparator.comparingInt((Item x) -> match(x) ? 0 : x.type == 4 ? 1 : 2)
            .thenComparingInt(x -> x.type)
            .thenComparingInt(Brief::category)
            .thenComparing(NEWEST));
  }

  static List<Item> collapse(Collection<Item> entries) {
    Map<String, Item> unique = new LinkedHashMap<>();
    for (Item x : entries) {
      Item before = unique.get(key(x));
      if (before == null || x.type < before.type || (x.type == before.type && x.time > before.time))
        unique.put(key(x), x);
    }
    List<Item> rows = new ArrayList<>(unique.values());
    rows.sort(NEWEST);
    return rows;
  }

  static int[] stats(List<Item> list) {
    int[] count = new int[5];
    for (Item x : list) count[category(x)]++;
    return count;
  }

  static String summaryLine(List<Item> list) {
    if (list.isEmpty()) return "暂无符合条件的更新";
    int[] count = stats(list);
    StringJoiner join = new StringJoiner("  ·  ");
    for (int i = 0; i < 5; i++) if (count[i] != 0) join.add(CATEGORIES[i] + " " + count[i]);
    return join.toString();
  }

  static List<Item> highlights(List<Item> list, int count) {
    Set<String> seen = new HashSet<>();
    List<Item> picks = new ArrayList<>();
    for (Item x : list)
      if (x.type != 4 && seen.add(mod(x))) {
        picks.add(x);
        if (picks.size() == count) break;
      }
    return picks;
  }

  static String clip(String s, int n) {
    return s.codePointCount(0, s.length()) > n
        ? s.substring(0, s.offsetByCodePoints(0, n)) + "…"
        : s;
  }

  static String compact(Item x) {
    String m = label(mod(x)).split(" · ")[0];
    return clip(m, 18) + " · " + clip(heading(x), 35);
  }
}
