package dev.ahri.gtnhdaily;

import static dev.ahri.gtnhdaily.Feed.*;
import static dev.ahri.gtnhdaily.Store.*;

import android.app.*;
import android.content.*;
import android.os.*;
import android.service.notification.*;
import java.util.*;

public class DiscordListener extends NotificationListenerService {
  static boolean access(Context c) {
    if (Build.VERSION.SDK_INT >= 27)
      return c.getSystemService(NotificationManager.class)
          .isNotificationListenerAccessGranted(new ComponentName(c, DiscordListener.class));
    String list =
        android.provider.Settings.Secure.getString(
            c.getContentResolver(), "enabled_notification_listeners");
    return list != null
        && Arrays.asList(list.split(":"))
            .contains(new ComponentName(c, DiscordListener.class).flattenToString());
  }

  static boolean active(Context c) {
    return (prefs(c).getInt("mask", 3) & 16) != 0 && access(c);
  }

  static String link(SharedPreferences p) {
    String id = p.getString("channel", DiscordFilter.DEFAULT_ID);
    return DiscordFilter.BASE + (id.isEmpty() ? "" : "/" + id);
  }

  private String field(Bundle b, String key) {
    CharSequence v = b.getCharSequence(key);
    return v == null ? "" : v.toString();
  }

  @Override
  public void onNotificationPosted(StatusBarNotification sbn) {
    if (!"com.discord".equals(sbn.getPackageName())) return;
    SharedPreferences p = prefs(this);
    if ((p.getInt("mask", 3) & 16) == 0) return;
    Notification n = sbn.getNotification();
    if (n == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0 || n.extras == null) return;
    Bundle b = n.extras;
    String header =
        field(b, Notification.EXTRA_TITLE)
            + " "
            + field(b, Notification.EXTRA_TITLE_BIG)
            + " "
            + field(b, Notification.EXTRA_SUB_TEXT)
            + " "
            + field(b, Notification.EXTRA_CONVERSATION_TITLE)
            + " "
            + field(b, Notification.EXTRA_SUMMARY_TEXT);
    String ids =
        sbn.getTag() + " " + n.getShortcutId() + " " + n.getGroup() + " " + n.getChannelId();
    if (!DiscordFilter.accepts(
        sbn.getPackageName(), header, ids, p.getString("channel", DiscordFilter.DEFAULT_ID)))
      return;
    List<Item> records = decode(p.getString("feed4", "[]"));
    List<Item> added = new ArrayList<>();
    long now = sbn.getPostTime();
    android.os.Parcelable[] messages = b.getParcelableArray(Notification.EXTRA_MESSAGES);
    if (messages != null) {
      for (android.os.Parcelable packet : messages) {
        if (!(packet instanceof Bundle)) continue;
        Bundle message = (Bundle) packet;
        long time = message.getLong("time", now);
        if (time <= 0 || time > now + 60000 || time < now - 86400000L) continue;
        collect(records, added, field(message, "text"), Math.min(time, now), p);
      }
    }
    if (messages == null || messages.length == 0) {
      String text = field(b, Notification.EXTRA_BIG_TEXT);
      if (text.isEmpty()) text = field(b, Notification.EXTRA_TEXT);
      if (text.isEmpty()) text = "收到一条频道通知，点按前往 Discord 查看";
      collect(records, added, text, now, p);
    }
    if (added.isEmpty()) return;
    records.addAll(added);
    records.sort(NEWEST);
    if (records.size() > 60) records = records.subList(0, 60);
    p.edit().putString("feed4", encode(records)).putLong("sync4", now).apply();
  }

  private void collect(
      List<Item> old, List<Item> added, String text, long time, SharedPreferences p) {
    String value = Brief.clip(text.replaceAll("\\s+", " ").trim(), 600);
    if (value.isEmpty()) return;
    for (Item i : old) if (i.detail.equals(value) && Math.abs(i.time - time) < DAY) return;
    for (Item i : added) if (i.detail.equals(value)) return;
    boolean used;
    do {
      used = false;
      for (Item i : old)
        if (i.time == time) {
          used = true;
          break;
        }
      for (Item i : added)
        if (i.time == time) {
          used = true;
          break;
        }
      if (used) time--;
    } while (used);
    added.add(new Item(4, "特性前瞻", "#upcoming-features", value, link(p), time));
  }
}
