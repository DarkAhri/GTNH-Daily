package dev.ahri.gtnhdaily;

import static dev.ahri.gtnhdaily.Feed.*;

import android.content.*;
import java.util.*;
import java.util.concurrent.*;

final class Store {
  static synchronized SharedPreferences prefs(Context c) {
    SharedPreferences p = c.getSharedPreferences("daily", Context.MODE_PRIVATE);
    if (!p.getBoolean("logV2", false)) {
      int old = p.getInt("mask", 15);
      // Preserve the opted-in Discord bit, channel records, bookmarks and scheduled time.
      SharedPreferences.Editor e =
          p.edit()
              .putBoolean("logV2", true)
              .putInt("mask", (old & 16) | 3)
              .remove("updated")
              .remove("success")
              .remove("digest")
              .remove("digestSummary")
              .remove("digestTime");
      for (int k = 0; k < 4; k++) e.remove("feed" + k).remove("sync" + k).remove("since" + k);
      e.apply();
    }
    return p;
  }

  // Cache the parsed history and invalidate it when preferences change.
  private static final Map<Integer, String> json = new HashMap<>();
  private static final Map<Integer, List<Item>> parsed = new HashMap<>();

  static synchronized List<Item> records(SharedPreferences p, int i) {
    String val = p.getString("feed" + i, "[]");
    if (!val.equals(json.get(i))) {
      parsed.put(i, decode(val));
      json.put(i, val);
    }
    return parsed.get(i);
  }

  static List<Item> items(SharedPreferences p) {
    List<Item> all = new ArrayList<>();
    for (int i : new int[] {0, 1, 4}) all.addAll(records(p, i));
    all.sort(NEWEST);
    return all;
  }

  static final Object LOCK = new Object();

  static int refresh(Context context, int mask) {
    return refresh(context, mask, null);
  }

  static void translateCached(Context c) {
    synchronized (LOCK) {
      SharedPreferences p = prefs(c);
      try (Chinese tr = new Chinese(c, items(p))) {
        boolean missing = false;
        for (int i = 0; i < 2; i++) {
          List<Item> list = new ArrayList<>();
          for (Item x : records(p, i)) {
            if (x.title.equals(Chinese.PENDING) || x.title.isEmpty()) {
              String title;
              try {
                title = tr.title(x.detail);
              } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
              }
              x = new Item(i, x.tag, title, x.detail, x.url, x.time);
              missing |= title.equals(Chinese.PENDING);
            }
            list.add(x);
          }
          p.edit().putString("feed" + i, encode(list)).apply();
        }
        p.edit().putBoolean("pending", missing).apply();
      }
    }
  }

  static int refresh(Context context, int mask, java.util.function.Consumer<List<Item>> ui) {
    synchronized (LOCK) {
      return run(context, mask, ui);
    }
  }

  static int run(Context c, int mask, java.util.function.Consumer<List<Item>> ui) {
    SharedPreferences p = prefs(c);
    int good = (mask & 16) != 0 && DiscordListener.active(c) ? 16 : 0;
    long now = System.currentTimeMillis();
    ExecutorService pool = Executors.newFixedThreadPool(2);
    Map<Integer, Future<List<Item>>> jobs = new LinkedHashMap<>();
    if ((mask & 1) != 0)
      jobs.put(0, pool.submit(() -> builds(p.getLong("sync0", 0), records(p, 0))));
    if ((mask & 2) != 0) jobs.put(1, pool.submit(() -> organization(p.getLong("sync1", 0))));
    pool.shutdown();
    List<Item> old = items(p);
    List<Item> partial = new ArrayList<>(old);

    SharedPreferences.Editor e = p.edit();
    try (Chinese translator = new Chinese(c, old)) {
      boolean waiting = false;
      for (int k : jobs.keySet()) {
        try {
          List<Item> incoming = jobs.get(k).get(60, TimeUnit.SECONDS);
          if (ui != null && !incoming.isEmpty()) {
            partial.addAll(incoming);
            ui.accept(new ArrayList<>(partial));
          }
          Map<String, Item> unique = new LinkedHashMap<>();
          incoming.addAll(records(p, k));
          for (Item x : incoming) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            if (x.time < now - 30 * DAY) continue;
            String key = (k == 0 ? x.tag + "|" : "") + x.url;
            if (unique.containsKey(key)) continue;
            String title = x.title;
            if (title.isEmpty() || title.equals(Chinese.PENDING))
              title = translator.title(x.detail);
            if (title.equals(Chinese.PENDING)) waiting = true;
            unique.put(key, new Item(k, x.tag, title, x.detail, x.url, x.time));
          }
          List<Item> next = new ArrayList<>(unique.values());
          if (ui != null) {
            partial.removeIf(x -> x.type == k);
            partial.addAll(next);
            ui.accept(new ArrayList<>(partial));
          }
          next.sort(NEWEST);
          e.remove("error" + k).putString("feed" + k, encode(next)).putLong("sync" + k, now);
          good |= 1 << k;
        } catch (InterruptedException stop) {
          Thread.currentThread().interrupt();
          return 0;
        } catch (Exception ex) {
          jobs.get(k).cancel(true);
          e.putString("error" + k, Feed.reason(ex));
          android.util.Log.w("GTNHDaily", Feed.NAMES[k] + " refresh failed", ex);
        }
      }
      if ((good & 3) != 0) {
        for (Item it : old)
          if ((good & (1 << it.type)) == 0 && it.title.equals(Chinese.PENDING)) waiting = true;
        e.putLong("updated", now).putBoolean("pending", waiting);
      }
      Set<String> valid = new HashSet<>();
      for (Item x : old) if (x.time > now - 30 * DAY) valid.add(Brief.key(x));
      for (Item x : decode(p.getString("saved", "[]"))) valid.add(Brief.key(x));
      Set<String> read = new HashSet<>(p.getStringSet("read", Collections.emptySet()));
      // Read state is changed in the UI, so only prune when the history is large.
      if (read.size() > 8000 && read.retainAll(valid)) e.putStringSet("read", read);
      Set<String> delivered = new HashSet<>(p.getStringSet("sentIds", Collections.emptySet()));
      if (delivered.retainAll(valid)) e.putStringSet("sentIds", delivered);
      e.putInt("success", (p.getInt("success", 0) & ~mask) | good).commit();
      return good;
    } finally {
      pool.shutdownNow();
    }
  }
}
