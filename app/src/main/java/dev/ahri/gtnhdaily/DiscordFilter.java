package dev.ahri.gtnhdaily;

import java.util.*;
import java.util.regex.*;

final class DiscordFilter {
  static final String SERVER = "181078474394566657";
  static final String BASE = "https://discord.com/channels/" + SERVER;
  static final String DEFAULT_ID = "295669878222880769";
  static final Pattern GUILD =
      Pattern.compile(
          "(?i)(?<![a-z0-9])(?:gtnh|g(?:reg)?[ .:_-]?t(?:ech)?[ :_-]*new["
              + " _-]*horizons)(?![a-z0-9])");
  static final Pattern CHANNEL =
      Pattern.compile("(?i)(?<![a-z0-9_-])(?:upcoming|uncoming)[ _-]features?(?![a-z0-9_-])");

  static String channel(String s) {
    Matcher m =
        Pattern.compile(
                "^(?:https://(?:(?:canary|ptb)\\.)?discord(?:app)?\\.com/channels/"
                    + SERVER
                    + "/)?([0-9]{17,20})(?:/[0-9]{17,20})?/?(?:[?].*)?$")
            .matcher(s.trim());
    return m.matches() ? m.group(1) : "";
  }

  static boolean accepts(String pkg, String header, String ids, String channel) {
    if (!"com.discord".equals(pkg)) return false;
    if (!channel.isEmpty()
        && Pattern.compile("(?<![0-9])" + Pattern.quote(channel) + "(?![0-9])").matcher(ids).find())
      return true;
    return (GUILD.matcher(header).find() || ids.contains(SERVER)) && CHANNEL.matcher(header).find();
  }
}
