package dev.ahri.gtnhdaily;

import java.io.*;
import java.util.*;
import java.util.regex.*;

final class Terms {
  final Map<String, String> map = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
  final Pattern tokens;

  Terms(InputStream stream) throws Exception {
    try (BufferedReader r = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
      String s;
      while ((s = r.readLine()) != null) {
        String[] kv = s.split("=", 2);
        if (kv.length == 2) map.put(kv[0], kv[1]);
      }
    }
    List<String> keys = new ArrayList<>(map.keySet());
    keys.sort((a, b) -> b.length() - a.length());
    StringJoiner options = new StringJoiner("|");
    for (String k : keys) options.add(Pattern.quote(k));
    tokens = Pattern.compile("(?i)(?<![a-z0-9_])(" + options + ")(?:s)?(?![a-z0-9_])");
  }

  List<String> find(String s) {
    Matcher m = tokens.matcher(s);
    List<String> found = new ArrayList<>();
    while (m.find()) {
      String term = map.get(m.group(1));
      if (!found.contains(term)) found.add(term);
    }
    return found;
  }

  String tidy(String raw, String result) {
    if (raw.toLowerCase(Locale.ROOT).contains("ore dictionary"))
      result = result.replace("矿石字典", "矿物词典").replace("矿物字典", "矿物词典");
    if (raw.toLowerCase(Locale.ROOT).contains("energy hatch"))
      result = result.replace("能源舱", "能源仓").replace("能量舱", "能源仓");
    for (String rule :
        new String[] {
          "多块结构=多方块结构",
          "多区块结构=多方块结构",
          "输入公共汽车=输入总线",
          "输出公共汽车=输出总线",
          "输出巴士=输出总线",
          "输入巴士=输入总线",
          "工具提示=物品提示",
          "物品清单=物品栏",
          "自动制作=自动合成",
          "组装线=装配线",
          "存储单元=存储元件",
          "制作配方=合成配方"
        }) {
      String[] q = rule.split("=");
      result = result.replace(q[0], q[1]);
    }
    return result;
  }

  String exact(String raw) {
    String[] verbs = {"add", "fix", "remove", "improve", "update", "optimize", "disable", "enable"};
    String[] zh = {"新增", "修复", "移除", "改进", "更新", "优化", "禁用", "启用"};
    String text = raw.trim().replaceFirst("[.!]$", "");
    for (int i = 0; i < verbs.length; i++) {
      if (!text.toLowerCase(Locale.ROOT).startsWith(verbs[i] + " ")) continue;
      String phrase = text.substring(verbs[i].length() + 1).replaceFirst("(?i)^(the|a|an) ", "");
      Matcher m = tokens.matcher(phrase);
      if (m.matches()) return zh[i] + map.get(m.group(1));
    }
    return null;
  }
}
