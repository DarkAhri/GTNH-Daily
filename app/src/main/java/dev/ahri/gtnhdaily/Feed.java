package dev.ahri.gtnhdaily;

import java.io.*;
import java.net.*;
import java.time.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

final class Feed {
  static final String[] NAMES = {"Daily", "合并", "旧收藏", "旧收藏", "Discord"};
  static final String[] LABELS = {"Daily 构建日志", "组织已合并 PR"};
  static final long DAY = 86400000L;
  static final Comparator<Item> NEWEST = (a, b) -> Long.compare(b.time, a.time);

  static class Item {
    final int type;
    final String tag, title, detail, url;
    final long time;

    Item(int k, String g, String t, String d, String u, long when) {
      type = k;
      tag = g;
      title = t;
      detail = d;
      url = u;
      time = when;
    }

    JSONArray encode() {
      return new JSONArray().put(type).put(tag).put(title).put(detail).put(url).put(time);
    }

    static Item decode(JSONArray a) throws JSONException {
      return new Item(
          a.getInt(0),
          a.getString(1),
          a.getString(2),
          a.getString(3),
          a.getString(4),
          a.getLong(5));
    }
  }

  static String clean(String s, int n) {
    s = s.replaceAll("https?://\\S+", "").replaceAll("[\\p{Cntrl}\\s]+", " ").trim();
    return s.length() > n ? s.substring(0, n) + "…" : s;
  }

  static final String ROOT = "https://api.github.com/repos/GTNewHorizons/DreamAssemblerXXL/";
  static final String INDEX =
      ROOT + "commits?path=releases%2Fchangelogs%2Fdaily%20builds&per_page=12";
  static final Pattern BUILD = Pattern.compile("(?i)from daily (\\d+) to (?:daily )?(\\d+)");
  static final Pattern ENTRY =
      Pattern.compile(
          "^>+\\s*[-*]\\s+(.+?)(?: by @\\S+)? in"
              + " (https://github[.]com/GTNewHorizons/([A-Za-z0-9_.-]+)/pull/[0-9]+)");

  static List<Item> daily(String body, String number, String page, long time) throws Exception {
    List<Item> out = new ArrayList<>();
    String section = "", heading = "";
    int sectionStart = 0;
    for (String raw : (body + "\n# End").split("\n")) {
      String line = raw.trim();
      if (line.startsWith("# ")) {
        if (!section.isEmpty() && out.size() == sectionStart) {
          out.add(
              new Item(
                  0,
                  "Daily " + number + " · " + section,
                  heading,
                  "",
                  page + "#" + section.replaceAll("[^a-zA-Z0-9_.-]", ""),
                  time));
        }
        section = "";
        sectionStart = out.size();
        Matcher updated = Pattern.compile("^# Updated - (.+?) - (.+?) --> (.+)$").matcher(line);
        if (updated.find()) {
          section = updated.group(1);
          heading = "版本更新   " + updated.group(2) + " → " + updated.group(3);
        } else if (line.startsWith("# New Mod - ")) {
          section = line.substring(12).split(":")[0];
          heading = "新增模组 " + line.substring(12);
        } else if (line.startsWith("# Removed - ")) {
          section = line.substring(12);
          heading = "移除模组 " + section;
        }
      }
      Matcher row = ENTRY.matcher(line);
      if (row.find()) {
        out.add(
            new Item(
                0,
                "Daily " + number + " · " + row.group(3),
                "",
                clean(row.group(1), 300),
                row.group(2),
                time));
      } else if (line.matches("^>+\\s*[-*]\\s+.+") && !section.isEmpty()) {
        String title =
            clean(line.replaceFirst("^>+\\s*[-*]\\s+", "").replaceFirst(" by @.*", ""), 300);
        if (!title.isEmpty())
          out.add(
              new Item(
                  0,
                  "Daily " + number + " · " + section,
                  "",
                  title,
                  page + "#row" + out.size(),
                  time));
      }
    }
    if (out.isEmpty()) throw new IOException("No changelog entries");
    return out;
  }

  static final String WEB = "https://github.com/GTNewHorizons/DreamAssemblerXXL/";
  static final String DIR = "releases/changelogs/daily%20builds/";
  static final String ATOM = WEB + "commits/master/" + DIR.substring(0, DIR.length() - 1) + ".atom";

  interface Request {
    String get(String url) throws Exception;
  }

  static class DailyBuild {
    final String sha, id, path;
    final long stamp;

    DailyBuild(String sha, Matcher m, String date) {
      this.sha = sha;
      id = m.group(2);
      stamp = Instant.parse(date).toEpochMilli();
      path = DIR + "changelog%20from%20daily%20" + m.group(1) + "%20to%20" + id + ".md";
    }
  }

  static String field(org.w3c.dom.Element e, String name) throws IOException {
    org.w3c.dom.Node node = e.getElementsByTagName(name).item(0);
    if (node == null) throw new IOException("Bad index");
    return node.getTextContent().trim();
  }

  static List<DailyBuild> index(String body, boolean atom) throws Exception {
    List<DailyBuild> rows = new ArrayList<>();
    if (atom) {
      if (body.length() > 1048576 || body.contains("<!DOCTYPE") || body.contains("<!ENTITY"))
        throw new IOException("Bad index");
      javax.xml.parsers.DocumentBuilderFactory factory =
          javax.xml.parsers.DocumentBuilderFactory.newInstance();
      factory.setExpandEntityReferences(false);
      javax.xml.parsers.DocumentBuilder parser = factory.newDocumentBuilder();
      parser.setEntityResolver(
          (pub, sys) -> {
            throw new org.xml.sax.SAXException("External entity");
          });
      org.w3c.dom.NodeList entries =
          parser
              .parse(new org.xml.sax.InputSource(new StringReader(body)))
              .getElementsByTagName("entry");
      for (int i = 0; i < entries.getLength() && rows.size() < 12; i++) {
        org.w3c.dom.Element e = (org.w3c.dom.Element) entries.item(i);
        Matcher m = BUILD.matcher(field(e, "title"));
        if (!m.find()) continue;
        String id = field(e, "id");
        String sha = id.substring(id.lastIndexOf('/') + 1);
        if (sha.matches("[0-9a-f]{40}")) rows.add(new DailyBuild(sha, m, field(e, "updated")));
      }
    } else {
      JSONArray changes = new JSONArray(body);
      for (int i = 0; i < changes.length(); i++) {
        JSONObject entry = changes.getJSONObject(i), commit = entry.getJSONObject("commit");
        Matcher m = BUILD.matcher(commit.getString("message"));
        String sha = entry.getString("sha");
        if (m.find() && sha.matches("[0-9a-f]{40}"))
          rows.add(new DailyBuild(sha, m, commit.getJSONObject("committer").getString("date")));
      }
    }
    if (rows.isEmpty()) throw new IOException("Bad index");
    return rows;
  }

  // Only accept a complete new file, never the release-wide changelog in the same commit.
  static String diff(String source, String path) throws IOException {
    String target = "+++ b/" + path.replace("%20", " ");
    StringBuilder md = new StringBuilder();
    int count = 0, expected = -1;
    boolean found = false;
    for (String line : source.split("\n")) {
      if (line.startsWith("diff --git ")) {
        if (found) break;
        continue;
      }
      if (!found) {
        found = line.trim().equals(target);
        continue;
      }
      if (expected < 0) {
        Matcher h = Pattern.compile("^@@ -0,0 [+]1(?:,([0-9]+))? @@.*").matcher(line);
        if (!h.matches()) break;
        expected = h.group(1) == null ? 1 : Integer.parseInt(h.group(1));
      } else if (line.startsWith("+")) {
        md.append(line.substring(1)).append('\n');
        count++;
      } else if (!line.startsWith("\\ No newline")) break;
    }
    if (count == 0 || count != expected) throw new IOException("Incomplete diff");
    return md.toString();
  }

  static class Failed extends IOException {
    Failed(String phase, Exception first, Exception backup) {
      super(phase + " · " + reason(first) + "，备用线路" + reason(backup), backup);
      addSuppressed(first);
    }
  }

  static String reason(Throwable e) {
    while (e instanceof java.util.concurrent.ExecutionException && e.getCause() != null)
      e = e.getCause();
    String s = e.getMessage();
    if (e instanceof Failed
        || e instanceof IOException && s != null && (s.startsWith("HTTP ") || s.startsWith("限流")))
      return s;
    if (e instanceof UnknownHostException) return "域名解析失败";
    if (e instanceof SocketTimeoutException || e instanceof java.util.concurrent.TimeoutException)
      return "请求超时";
    if (e instanceof javax.net.ssl.SSLException) return "安全连接失败";
    if (e instanceof SocketException) return "连接失败";
    if (e instanceof JSONException
        || e instanceof org.xml.sax.SAXException
        || e instanceof IllegalArgumentException
        || "Bad index".equals(s)
        || "No changelog entries".equals(s)
        || "Incomplete diff".equals(s)) return "日志格式异常";
    return "读取失败";
  }

  static List<Item> builds(long since, List<Item> cache) throws Exception {
    return builds(since, cache, Feed::fetch);
  }

  static List<Item> builds(long since, List<Item> cache, Request request) throws Exception {
    List<DailyBuild> changes;
    try {
      changes = index(request.get(ATOM), true);
    } catch (Exception first) {
      if (first instanceof InterruptedException || Thread.currentThread().isInterrupted())
        throw first;
      try {
        changes = index(request.get(INDEX), false);
      } catch (Exception backup) {
        throw new Failed("构建列表", first, backup);
      }
    }
    List<Item> result = new ArrayList<>();
    for (DailyBuild b : changes) {
      if (!result.isEmpty() && (since == 0 || b.stamp <= since)) break;
      if (cache.stream()
          .anyMatch(it -> it.time == b.stamp && it.tag.startsWith("Daily " + b.id + " · "))) break;
      String page = WEB + "blob/" + b.sha + "/" + b.path;
      try {
        String md = diff(request.get(WEB + "commit/" + b.sha + ".diff"), b.path);
        result.addAll(daily(md, b.id, page, b.stamp));
      } catch (Exception first) {
        if (first instanceof InterruptedException || Thread.currentThread().isInterrupted())
          throw first;
        try {
          JSONObject response =
              new JSONObject(request.get(ROOT + "contents/" + b.path + "?ref=" + b.sha));
          String md =
              new String(Base64.getMimeDecoder().decode(response.getString("content")), "UTF-8");
          result.addAll(daily(md, b.id, page, b.stamp));
        } catch (Exception backup) {
          if (backup instanceof InterruptedException || Thread.currentThread().isInterrupted())
            throw backup;
          try {
            String md =
                request.get(
                    "https://raw.githubusercontent.com/GTNewHorizons/DreamAssemblerXXL/"
                        + b.sha
                        + "/"
                        + b.path);
            result.addAll(daily(md, b.id, page, b.stamp));
          } catch (Exception raw) {
            Failed error = new Failed("Daily " + b.id + " 正文", first, backup);
            error.addSuppressed(raw);
            throw error;
          }
        }
      }
    }
    return result;
  }

  static String search(long from, int page) {
    String date =
        Instant.ofEpochMilli(from)
            .truncatedTo(java.time.temporal.ChronoUnit.MINUTES)
            .toString()
            .replace(":", "%3A");
    return "https://api.github.com/search/issues?q=org%3AGTNewHorizons%20is%3Apr%20is%3Amerged%20merged%3A%3E%3D"
        + date
        + "&sort=updated&order=desc&per_page=100&page="
        + page;
  }

  static List<Item> merged(JSONObject data) throws Exception {
    List<Item> out = new ArrayList<>();
    JSONArray records = data.getJSONArray("items");
    for (int i = 0; i < records.length(); i++) {
      JSONObject o = records.getJSONObject(i), pr = o.optJSONObject("pull_request");
      String url = o.optString("html_url");
      if (pr == null
          || pr.isNull("merged_at")
          || !url.matches("https://github[.]com/GTNewHorizons/[A-Za-z0-9_.-]+/pull/[0-9]+"))
        continue;
      String repo = url.split("/")[4];
      long when = Instant.parse(pr.getString("merged_at")).toEpochMilli();
      out.add(new Item(1, repo, "", clean(o.getString("title"), 300), url, when));
    }
    return out;
  }

  static List<Item> organization(long since) throws Exception {
    long now = System.currentTimeMillis(),
        start =
            since <= 0
                ? now - DAY
                : Math.min(now - DAY, Math.max(now - 7 * DAY, since - 3 * 3600000));
    List<Item> out = new ArrayList<>();
    for (int page = 1; page <= 10; page++) {
      JSONObject data = new JSONObject(download(search(start, page)));
      if (data.optBoolean("incomplete_results")) throw new IOException("Search incomplete");
      out.addAll(merged(data));
      if (data.getInt("total_count") <= page * 100) break;
      if (page == 10) throw new IOException("Search truncated");
    }
    return out;
  }

  static String download(String address) throws Exception {
    try {
      return fetch(address);
    } catch (IOException failure) {
      if (Thread.currentThread().isInterrupted()
          || failure.getMessage() != null
              && (failure.getMessage().startsWith("HTTP 4")
                  || failure.getMessage().startsWith("限流"))) throw failure;
      Thread.sleep(1300);
      return fetch(address);
    }
  }

  static String fetch(String address) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
    c.setConnectTimeout(10000);
    c.setReadTimeout(15000);
    c.setRequestProperty("User-Agent", "HorizonsDaily/1.0.0 (Android)");
    c.setRequestProperty(
        "Accept", address.startsWith("https://api.github.com/") ? "application/json" : "*/*");
    try {
      int status = c.getResponseCode();
      if (status == 429
          || status == 403
              && ("0".equals(c.getHeaderField("X-RateLimit-Remaining"))
                  || c.getHeaderField("Retry-After") != null)) {
        String until = "";
        try {
          long ts = Long.parseLong(c.getHeaderField("X-RateLimit-Reset")) * 1000L;
          if (ts > System.currentTimeMillis())
            until =
                "，"
                    + new java.text.SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(new Date(ts))
                    + " 后重试";
        } catch (NumberFormatException ignored) {
        }
        throw new IOException("限流（HTTP " + status + "）" + until);
      }
      if (status != 200) throw new IOException("HTTP " + status);
      try (InputStream in = c.getInputStream();
          ByteArrayOutputStream buf = new ByteArrayOutputStream()) {
        byte[] chunk = new byte[8192];
        int n;
        while ((n = in.read(chunk)) != -1) {
          if (buf.size() + n > 16777216 || Thread.currentThread().isInterrupted())
            throw new IOException();
          buf.write(chunk, 0, n);
        }
        return buf.toString("UTF-8");
      }
    } finally {
      c.disconnect();
    }
  }

  static String encode(Collection<Item> items) {
    JSONArray a = new JSONArray();
    for (Item x : items) a.put(x.encode());
    return a.toString();
  }

  static ArrayList<Item> decode(String saved) {
    ArrayList<Item> items = new ArrayList<>();
    try {
      JSONArray a = new JSONArray(saved);
      for (int i = 0; i < a.length(); i++) items.add(Item.decode(a.getJSONArray(i)));
    } catch (Exception ignored) {
    }
    return items;
  }

  static long next(long now, int minutes, ZoneId zone) {
    ZonedDateTime here = Instant.ofEpochMilli(now).atZone(zone);
    LocalTime at = LocalTime.of(minutes / 60, minutes % 60);
    LocalDate date = here.toLocalDate();
    ZonedDateTime next = date.atTime(at).atZone(zone);
    if (!next.isAfter(here)) next = date.plusDays(1).atTime(at).atZone(zone);
    return next.toInstant().toEpochMilli();
  }

  static String summary(List<Item> items, long since, long now, int mask) {
    int[] count = new int[5];
    StringJoiner words = new StringJoiner("   ");
    for (Item item : items)
      if ((mask & (1 << item.type)) != 0 && item.time > since && item.time <= now)
        count[item.type]++;
    for (int i = 0; i < 5; i++) if (count[i] > 0) words.add(NAMES[i] + " " + count[i]);
    return words.length() > 0 ? words.toString() : "暂无新动态";
  }
}
