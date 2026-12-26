package dev.ahri.gtnhdaily;

import static dev.ahri.gtnhdaily.Feed.*;

import java.nio.file.*;
import java.time.*;
import java.util.*;

public class FeedTest {
  static void check(boolean ok) {
    if (!ok) throw new AssertionError();
  }

  static void routes() throws Exception {
    String sha = "0123456789012345678901234567890123456789",
        msg = "Upload daily changelog from daily 915 to 918",
        date = "2026-12-25T11:02:14Z";
    String atom =
        "<feed xmlns='http://www.w3.org/2005/Atom'><entry><id>tag:github.com,2008:Grit::Commit/"
            + sha
            + "</id><title>"
            + msg
            + "</title><updated>"
            + date
            + "</updated></entry></feed>";
    String api =
        "[{\"sha\":\""
            + sha
            + "\",\"commit\":{\"message\":\""
            + msg
            + "\",\"committer\":{\"date\":\""
            + date
            + "\"}}}]";
    String patch =
        "+++ b/other.md\n"
            + "+>* Wrong in https://github.com/GTNewHorizons/Other/pull/1\n"
            + "diff --git a/x b/x\n"
            + "+++ b/releases/changelogs/daily builds/changelog from daily 915 to 918.md\t\n"
            + "@@ -0,0 +1,2 @@\n"
            + "+# Updated - ForestryMC - 1 --> 2\n"
            + "+>* Fix bees by @dev in https://github.com/GTNewHorizons/ForestryMC/pull/142\n"
            + "diff --git a/z b/z\n"
            + "+>* Wrong in https://github.com/GTNewHorizons/Other/pull/2\n";
    String md =
        "# Updated - ForestryMC - 1 --> 2\n"
            + ">* Fix bees by @dev in https://github.com/GTNewHorizons/ForestryMC/pull/142";
    Request web =
        url -> {
          if (url.equals(ATOM)) return atom;
          if (url.equals(WEB + "commit/" + sha + ".diff")) return patch;
          throw new AssertionError(url);
        };
    List<Item> fresh = builds(0, new ArrayList<>(), web);
    check(
        fresh.size() == 1
            && fresh.get(0).tag.equals("Daily 918 · ForestryMC")
            && fresh.get(0).detail.equals("Fix bees"));
    check(
        builds(
                0,
                fresh,
                url -> {
                  check(url.equals(ATOM));
                  return atom;
                })
            .isEmpty());
    Request apiOnly =
        url -> {
          if (url.equals(INDEX)) return api;
          if (url.startsWith(ROOT + "contents/"))
            return "{\"content\":\""
                + Base64.getEncoder().encodeToString(md.getBytes("UTF-8"))
                + "\"}";
          throw new java.net.UnknownHostException();
        };
    check(encode(fresh).equals(encode(builds(0, new ArrayList<>(), apiOnly))));
    Request limited =
        url -> {
          if (url.equals(ATOM)) return atom;
          if (url.endsWith(".diff")) return patch.replace("+1,2", "+1,3");
          if (url.startsWith("https://raw.githubusercontent.com/")) return md;
          throw new java.io.IOException("限流（HTTP 403）");
        };
    check(encode(fresh).equals(encode(builds(0, new ArrayList<>(), limited))));
    try {
      builds(
          0,
          fresh,
          url -> {
            if (url.equals(ATOM)) throw new java.net.SocketTimeoutException();
            throw new java.io.IOException("限流（HTTP 403）");
          });
      throw new AssertionError();
    } catch (Failed failure) {
      check(
          reason(failure).contains("构建列表")
              && reason(failure).contains("请求超时")
              && reason(failure).contains("403"));
    }
    System.out.println("PASS web/API/raw, cache, truncated diff, separate errors");
  }

  public static void main(String[] args) throws Exception {
    routes();
    List<Item> data = new ArrayList<>();
    String pr =
        "{\"items\":[{\"title\":\"Patch\",\"html_url\":\"https://github.com/GTNewHorizons/GT5-Unofficial/pull/123\",\"pull_request\":{\"merged_at\":\"2026-01-01T01:00:00Z\"}},{\"title\":\"Ignored"
            + " issue\"}]}";
    check(merged(new org.json.JSONObject(pr)).size() == 1);
    check(merged(new org.json.JSONObject(pr.replace("GTNewHorizons", "Other"))).size() == 0);
    for (int i = 0; i < 2; i++) {
      List<Item> parsed;
      if (args.length == 0) parsed = i == 0 ? builds(0, Collections.emptyList()) : organization(0);
      else if (i == 0) {
        String body =
            new org.json.JSONObject(Files.readString(Path.of(args[0], "daily")))
                .getString("content");
        parsed =
            daily(
                new String(Base64.getMimeDecoder().decode(body), "UTF-8"),
                "918",
                "https://github.com/GTNewHorizons/DreamAssemblerXXL",
                System.currentTimeMillis());
      } else parsed = merged(new org.json.JSONObject(Files.readString(Path.of(args[0], "latest"))));
      check(i == 1 || !parsed.isEmpty());
      check(encode(parsed).equals(encode(decode(encode(parsed)))));
      for (Item x : parsed)
        check(x.type == i && x.time > 0 && x.url.startsWith("https://github.com/GTNewHorizons/"));
      System.out.println(NAMES[i] + " " + parsed.size());
      data.addAll(parsed);
    }
    String id = DiscordFilter.DEFAULT_ID;
    String url = DiscordFilter.BASE + "/" + id + "/1552898536025358406";
    check(DiscordFilter.channel(url).equals(id));
    check(DiscordFilter.channel(url.replace("181078474394566657", "123456789101112131")).isEmpty());
    check(
        DiscordFilter.accepts("com.discord", "Dev (#upcoming-features, GT New Horizons)", "", id));
    check(
        DiscordFilter.accepts(
            "com.discord", "GregTech: New Horizons • #upcoming-features", "", id));
    check(DiscordFilter.accepts("com.discord", "New message", "channel_" + id, id));
    check(!DiscordFilter.accepts("com.discord", "Other | #upcoming-features", "", id));
    check(!DiscordFilter.accepts("com.discord", "GTNH | #general", "", id));
    check(!DiscordFilter.accepts("other.app", "GTNH | #upcoming-features", id, id));
    long when = Instant.parse("2026-12-26T00:59:00Z").toEpochMilli();
    ZoneId cn = ZoneId.of("Asia/Shanghai");
    check(next(when, 540, cn) == when + 60000);
    check(next(when + 60000, 540, cn) == when + 60000 + DAY);
    long dst = Instant.parse("2026-03-07T15:00:00Z").toEpochMilli();
    check(
        next(dst, 540, ZoneId.of("America/New_York"))
            == Instant.parse("2026-03-08T13:00:00Z").toEpochMilli());
    Item dc = new Item(4, "特性前瞻", "#upcoming-features", "Example", url, when);
    data.add(dc);
    check(summary(data, when - 1, when, 16).equals("Discord 1"));
    check(summary(data, when, when + 30000, 16).equals("暂无新动态"));
    check(!summary(data, 0, when, 15).contains("Discord"));
    System.out.println(
        "PASS: parsing, roundtrip, channel matching, filters, timestamps, day rollover and DST");
  }
}
