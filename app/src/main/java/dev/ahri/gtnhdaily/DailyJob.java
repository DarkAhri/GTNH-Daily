package dev.ahri.gtnhdaily;

import static dev.ahri.gtnhdaily.Feed.*;
import static dev.ahri.gtnhdaily.Store.*;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import java.time.*;
import java.util.*;

public class DailyJob extends JobService {
  static final int A = 710, B = 711;
  static final String CHANNEL = "daily";

  static void channel(Context c) {
    NotificationChannel n =
        new NotificationChannel(CHANNEL, "GTNH 每日简报", NotificationManager.IMPORTANCE_DEFAULT);
    n.setDescription("每日一次，汇总所选来源的新动态");
    c.getSystemService(NotificationManager.class).createNotificationChannel(n);
  }

  static boolean allowed(Context c) {
    NotificationManager nm = c.getSystemService(NotificationManager.class);
    NotificationChannel n = nm.getNotificationChannel(CHANNEL);
    return nm.areNotificationsEnabled()
        && n != null
        && n.getImportance() != NotificationManager.IMPORTANCE_NONE;
  }

  static boolean schedule(Context c, int id, long at) {
    JobScheduler scheduler = c.getSystemService(JobScheduler.class);
    JobInfo info =
        new JobInfo.Builder(id, new ComponentName(c, DailyJob.class))
            .setRequiredNetworkType(
                (prefs(c).getInt("mask", 3) & 3) == 0
                    ? JobInfo.NETWORK_TYPE_NONE
                    : JobInfo.NETWORK_TYPE_ANY)
            .setMinimumLatency(Math.max(1000, at - System.currentTimeMillis()))
            .setBackoffCriteria(900000, JobInfo.BACKOFF_POLICY_LINEAR)
            .setPersisted(true)
            .build();
    boolean ok = scheduler.schedule(info) == JobScheduler.RESULT_SUCCESS;
    if (ok) prefs(c).edit().putLong("due", at).apply();
    return ok;
  }

  static boolean reset(Context c) {
    SharedPreferences p = prefs(c);
    JobScheduler js = c.getSystemService(JobScheduler.class);
    js.cancel(A);
    js.cancel(B);
    p.edit().remove("retryMask").remove("retryEnd").apply();
    if (!p.getBoolean("enabled", false)) return true;
    return schedule(
        c, A, next(System.currentTimeMillis(), p.getInt("minutes", 540), ZoneId.systemDefault()));
  }

  static void ensure(Context c) {
    JobScheduler js = c.getSystemService(JobScheduler.class);
    if (prefs(c).getBoolean("enabled", false)
        && js.getPendingJob(A) == null
        && js.getPendingJob(B) == null) reset(c);
  }

  static boolean post(Context c, boolean test, int good) {
    if (!allowed(c)) return false;
    SharedPreferences p = prefs(c);
    long now = System.currentTimeMillis();
    int mask = p.getInt("mask", 3);
    List<Item> all = items(p);
    Brief choices = new Brief(p);
    Set<String> delivered = new HashSet<>(p.getStringSet("sentIds", Collections.emptySet()));
    List<Item> fresh = new ArrayList<>();
    boolean supplement = !test && LocalDate.now().toString().equals(p.getString("lastDay", ""));
    if (supplement) {
      fresh.addAll(decode(p.getString("digest", "[]")));
      Set<String> times = p.getStringSet("discordTimes", Collections.emptySet());
      for (Item x : all) if (x.type == 4 && times.contains(Long.toString(x.time))) fresh.add(x);
    }
    for (Item x : all) {
      if ((mask & good & (1 << x.type)) == 0 || x.time > now || !choices.accept(x)) continue;
      long last = p.getLong("since" + x.type, now - DAY);
      // Revisit the previous window to catch delayed indexing, using the delivered ID set to
      // suppress repeats.
      long from =
          test
              ? now - DAY
              : last
                  - (p.contains("sentIds") && p.contains("since" + x.type) && x.type != 4
                      ? 3 * 3600000L
                      : 0);
      if (x.time <= from || (!test && delivered.contains(Brief.key(x)))) continue;
      fresh.add(x);
    }
    fresh = Brief.collapse(fresh);
    choices.prioritize(fresh);
    String title = test ? "GTNH 日报 · 测试通知" : "GTNH 日报 · " + fresh.size() + " 条更新";
    String text = Brief.summaryLine(fresh);
    if (test && fresh.isEmpty()) text = "通知正常，点按查看中文日志";
    if (!test && (good & mask) != mask) text += "（部分来源未更新）";
    StringBuilder big = new StringBuilder(text);
    for (Item item : Brief.highlights(fresh, 4))
      big.append("\n").append(choices.match(item) ? "★ " : "").append(Brief.compact(item));
    Intent open =
        new Intent(c, MainActivity.class)
            .setAction(test ? Intent.ACTION_MAIN : "dev.ahri.gtnhdaily.DIGEST")
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
    Notification notification =
        new Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.notify)
            .setColor(0xffffa559)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setOnlyAlertOnce(supplement)
            .setStyle(new Notification.BigTextStyle().bigText(big))
            .setContentIntent(
                PendingIntent.getActivity(
                    c, 1, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
            .build();
    try {
      c.getSystemService(NotificationManager.class).notify(test ? 12 : 11, notification);
    } catch (SecurityException denied) {
      return false;
    }
    if (!test) {
      // Keep the public digest stable when the main feed is refreshed. Private
      // Discord records are referenced by timestamp, never copied to a second cache.
      List<Item> publicItems = new ArrayList<>();
      Set<String> discordTimes = new HashSet<>();
      for (Item x : fresh)
        if (x.type == 4) discordTimes.add(Long.toString(x.time));
        else publicItems.add(x);
      for (Item x : fresh) delivered.add(Brief.key(x));
      SharedPreferences.Editor e =
          p.edit()
              .putStringSet("sentIds", delivered)
              .putString("lastDay", LocalDate.now().toString())
              .putLong("digestTime", now)
              .putString("digest", encode(publicItems))
              .putStringSet("discordTimes", discordTimes)
              .putString("digestSummary", text);
      for (int i : new int[] {0, 1, 4})
        if ((good & (1 << i)) != 0)
          e.putLong("since" + i, i == 4 ? now : Math.min(now, p.getLong("sync" + i, now)));
      e.commit();
    }
    return true;
  }

  private Thread running;

  @Override
  public boolean onStartJob(JobParameters job) {
    SharedPreferences p = prefs(this);
    if (!p.getBoolean("enabled", false)) return false;
    int mask = p.getInt("mask", 3);
    boolean sent = LocalDate.now().toString().equals(p.getString("lastDay", ""));
    long at = System.currentTimeMillis();
    int retry = p.getInt("retryMask", 0) & mask;
    long end = p.getLong("retryEnd", 0);
    boolean retrying = retry != 0 && end > at;
    boolean active = (!sent || retrying) && allowed(this);
    int request = retrying ? retry : mask;
    running =
        new Thread(
            () -> {
              int good = active ? refresh(this, request) : 0;
              Thread owner = Thread.currentThread();
              new Handler(Looper.getMainLooper())
                  .post(
                      () -> {
                        if (running != owner || !p.getBoolean("enabled", false)) return;
                        running = null;
                        long now = System.currentTimeMillis();
                        int missing = active ? request & ~good & 3 : 0;
                        long nextRun = next(now, p.getInt("minutes", 540), ZoneId.systemDefault());
                        long deadline =
                            retrying ? end : Math.min(now + 3 * 3600000L, nextRun - 1000);
                        if (active && good != 0) {
                          int previous = retrying && sent ? p.getInt("postedMask", 0) : 0;
                          if (post(this, false, good | previous))
                            p.edit().putInt("postedMask", previous | good).apply();
                        }
                        boolean more = missing != 0 && now + 900000L < deadline;
                        p.edit()
                            .putInt("retryMask", more ? missing : 0)
                            .putLong("retryEnd", more ? deadline : 0)
                            .apply();
                        boolean ok =
                            schedule(
                                this, job.getJobId() == A ? B : A, more ? now + 900000L : nextRun);
                        jobFinished(job, !ok);
                      });
            });
    running.start();
    return true;
  }

  @Override
  public boolean onStopJob(JobParameters job) {
    if (running != null) running.interrupt();
    running = null;
    return prefs(this).getBoolean("enabled", false);
  }
}
