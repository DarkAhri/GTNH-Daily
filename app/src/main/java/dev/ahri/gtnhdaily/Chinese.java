package dev.ahri.gtnhdaily;

import static dev.ahri.gtnhdaily.Feed.*;

import android.content.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;

final class Chinese implements AutoCloseable {
  private final Context ctx;
  private final Map<String, String> known = new HashMap<>();
  private final Map<String, String> memory = new HashMap<>();
  private LocalMT mt;
  private boolean unavailable;
  static final String PENDING = "翻译暂不可用";

  Chinese(Context c, List<Item> old) {
    ctx = c;
    for (Item i : old)
      if (i.type <= 1 && !i.title.isEmpty() && !i.title.equals(PENDING) && !i.detail.isEmpty())
        memory.put(i.detail, i.title);
    try (BufferedReader in =
        new BufferedReader(new InputStreamReader(c.getAssets().open("terms.tsv"), "UTF-8"))) {
      String line;
      while ((line = in.readLine()) != null) {
        String[] pair = line.split("\t", 2);
        known.put(pair[0], pair[1]);
      }
    } catch (IOException ignored) {
    }
  }

  static String key(String s) throws Exception {
    byte[] b = MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8"));
    StringBuilder h = new StringBuilder();
    for (byte x : b) h.append(Integer.toHexString((x & 255) + 256).substring(1));
    return h.toString();
  }

  private Terms terms;

  private void prepare() throws Exception {
    mt = new LocalMT(Models.prepare(ctx, false), ctx.getAssets().open("dictionary.tsv"));
  }

  String title(String s) throws InterruptedException {
    if (memory.containsKey(s)) return memory.get(s);
    try {
      String hand = known.get(key(s));
      if (hand != null) return hand;
      if (s.matches(".*[一-鿿].*") && !s.matches(".*[a-zA-Z]{6}.*")) return s;
      if (s.startsWith("Spotless apply for branch "))
        return "为分支 " + s.substring("Spotless apply for branch ".length()) + " 应用代码格式化";
      if (terms == null) terms = new Terms(ctx.getAssets().open("gt-terms.txt"));
      String exact = terms.exact(s);
      if (exact != null) return exact;
      if (unavailable) return PENDING;
      if (mt == null) prepare();
      String translated =
          mt.translate(s)
              .replace("装载世界", "加载世界")
              .replace("库存", "物品栏")
              .replace("闪退事故", "崩溃")
              .replace("配方食谱", "配方")
              .replace("食谱", "配方")
              .replace("内存漏失", "内存泄漏")
              .replace("着色器包", "光影包")
              .replaceAll("([一-鿿]), *", "$1，")
              .replaceAll("([一-鿿]) *: *", "$1：");
      if (!translated.matches(".*[一-鿿].*") || translated.matches("(?s).*(.{1,12})\\1\\1\\1$"))
        return "代码调整 · " + s;
      translated = terms.tidy(s, translated);
      memory.put(s, translated);
      return translated;
    } catch (InterruptedException stopped) {
      throw stopped;
    } catch (Exception | LinkageError ex) {
      if (mt == null) unavailable = true;
      android.util.Log.w("GTNHDaily", "Translation unavailable", ex);
      return PENDING;
    }
  }

  public void close() {
    if (mt != null)
      try {
        mt.close();
      } catch (Exception ignored) {
      }
  }
}
