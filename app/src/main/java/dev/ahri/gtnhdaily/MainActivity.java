package dev.ahri.gtnhdaily;

import static dev.ahri.gtnhdaily.Feed.*;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class MainActivity extends Activity {
  int BG = 0xff10151c,
      PANEL = 0xff1b242f,
      FG = 0xfff5f4ed,
      MUTE = 0xffa4b2c3,
      ORANGE = 0xffffaf62,
      GREEN = 0xff74e1bc,
      LINE = 0xff303a47,
      PURPLE = 0xffb5afff;
  int[] COLORS = {ORANGE, 0xff85c5ff, GREEN, 0xffefd480, PURPLE};
  static final int FILL = -1, AUTO = -2;
  SharedPreferences p;
  LinearLayout screen, content;
  ScrollView scroll;
  boolean loading, settings, pendingTest;
  int filter = -1, limit = 25;
  List<Item> bookmarks;

  boolean light, byMod, follow, unread, downloading;
  int category = -1;
  String q = "";
  LocalDate day;
  Brief reader;
  Terms lexicon;

  int dp(int x) {
    return Math.round(getResources().getDisplayMetrics().density * x);
  }

  int size(int x) {
    return x < 0 ? x : dp(x);
  }

  <T extends View> T add(LinearLayout parent, T child, int w, int h, int top) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size(w), size(h), w == 0 ? 1 : 0);
    lp.topMargin = dp(top);
    parent.addView(child, lp);
    return child;
  }

  void pad(View v, int x, int y) {
    v.setPadding(dp(x), dp(y), dp(x), dp(y));
  }

  LinearLayout box(boolean vertical) {
    LinearLayout v = new LinearLayout(this);
    v.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
    v.setGravity(Gravity.CENTER_VERTICAL);
    return v;
  }

  GradientDrawable shape(int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(dp(radius));
    return d;
  }

  void press(View v, int color, int radius, Runnable f) {
    v.setBackground(
        new RippleDrawable(
            ColorStateList.valueOf(0x33ffffff), shape(color, radius), shape(Color.WHITE, radius)));
    v.setOnClickListener(x -> f.run());
    v.setFocusable(true);
  }

  TextView text(String s, int sp, int color, boolean bold) {
    TextView v = new TextView(this);
    v.setText(s);
    v.setTextSize(sp);
    v.setTextColor(color);
    v.setIncludeFontPadding(false);
    v.setGravity(Gravity.CENTER_VERTICAL);
    if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    v.setLineSpacing(dp(1), 1);
    return v;
  }

  TextView label(LinearLayout b, String s, int sp, int col, boolean bold, int top) {
    return add(b, text(s, sp, col, bold), FILL, AUTO, top);
  }

  ImageView image(int id, int col, int margin) {
    ImageView v = new ImageView(this);
    pad(v, margin, margin);
    v.setImageDrawable(new Art(id, col));
    return v;
  }

  ImageView button(LinearLayout b, int id, int col, String desc, Runnable f) {
    ImageView v = add(b, image(id, col, 11), 44, 44, 0);
    v.setContentDescription(desc);
    press(v, 0, 18, f);
    return v;
  }

  TextView action(LinearLayout b, String s, Runnable f) {
    TextView t = label(b, s, 15, BG, true, 12);
    t.setGravity(Gravity.CENTER);
    pad(t, 10, 13);
    press(t, ORANGE, 13, f);
    return t;
  }

  void toast(String msg) {
    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
  }

  String stamp(long t, String template) {
    return DateTimeFormatter.ofPattern(template, Locale.CHINA)
        .format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()));
  }

  String time(int n) {
    return String.format(Locale.ROOT, "%02d:%02d", n / 60, n % 60);
  }

  String hour() {
    return time(p.getInt("minutes", 540));
  }

  String ago(long t) {
    long diff = Math.max(0, (System.currentTimeMillis() - t) / 60000);
    return diff < 1
        ? "刚刚"
        : diff < 60 ? diff + " 分钟前" : diff < 1440 ? (diff / 60) + " 小时前" : stamp(t, "MM/dd HH:mm");
  }

  void open(String url) {
    try {
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    } catch (Exception e) {
      toast("未找到可打开链接的应用");
    }
  }

  @Override
  public void onCreate(Bundle state) {
    p = Store.prefs(this);
    int theme = p.getInt("theme", 0);
    light = theme == 1 || (theme == 0 && (getResources().getConfiguration().uiMode & 48) == 16);
    if (light) {
      setTheme(R.style.Day);
      BG = 0xfff5f3ef;
      PANEL = 0xffffffff;
      FG = 0xff182434;
      MUTE = 0xff526176;
      ORANGE = 0xffa3490b;
      GREEN = 0xff11725b;
      PURPLE = 0xff5140ab;
      COLORS = new int[] {ORANGE, 0xff135d9b, GREEN, 0xff845307, PURPLE};
    }
    super.onCreate(state);
    byMod = p.getBoolean("group", true);
    try {
      lexicon = new Terms(getAssets().open("gt-terms.txt"));
    } catch (Exception ignored) {
    }

    DailyJob.channel(this);
    DailyJob.ensure(this);
    if ("dev.ahri.gtnhdaily.DIGEST".equals(getIntent().getAction())) filter = 6;
    if (state != null) {
      q = state.getString("q", "");
      unread = state.getBoolean("unread");
      follow = state.getBoolean("follow");
      category = state.getInt("category", -1);
      if (state.containsKey("day")) day = LocalDate.parse(state.getString("day"));
      filter = state.getInt("filter", -1);
      settings = state.getBoolean("settings");
      pendingTest = state.getBoolean("test");
    }
    if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
    screen = box(true);
    screen.setGravity(Gravity.TOP);
    screen.setBackgroundColor(BG);
    if (Build.VERSION.SDK_INT >= 30)
      screen.setOnApplyWindowInsetsListener(
          (v, in) -> {
            Insets i =
                in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return in;
          });
    setContentView(screen);
    if (System.currentTimeMillis() - p.getLong("updated", 0) > 900000) sync();
    else if (p.getBoolean("pending", false) && (Models.ready(this) || Models.bundled(this)))
      retranslate();
    if (state == null
        && filter != 6
        && !Models.ready(this)
        && !Models.bundled(this)
        && !p.getBoolean("packOffered", false)) {
      p.edit().putBoolean("packOffered", true).apply();
      modelPrompt();
    }
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putString("q", q);
    b.putBoolean("unread", unread);
    b.putBoolean("follow", follow);
    b.putInt("category", category);
    if (day != null) b.putString("day", day.toString());
    b.putInt("filter", filter);
    b.putBoolean("settings", settings);
    b.putBoolean("test", pendingTest);
  }

  @Override
  protected void onResume() {
    super.onResume();
    draw(false);
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    settings = false;
    pick("dev.ahri.gtnhdaily.DIGEST".equals(intent.getAction()) ? 6 : -1);
  }

  @Override
  public void onBackPressed() {
    if (settings) {
      settings = false;
      draw(true);
    } else if (!q.isEmpty() || day != null || category != -1 || follow || unread) {
      resetFilters();
      draw(true);
    } else if (filter != -1) {
      filter = -1;
      draw(true);
    } else super.onBackPressed();
  }

  List<Item> preview;

  void sync() {
    sync(filter == 0 || filter == 1 ? 1 << filter : 3);
  }

  void sync(int mask) {
    if (loading) return;
    loading = true;
    draw(false);
    new Thread(
            () -> {
              int ok =
                  Store.refresh(
                      getApplicationContext(),
                      mask,
                      snapshot ->
                          runOnUiThread(
                              () -> {
                                if (!isDestroyed()
                                    && !isFinishing()
                                    && !settings
                                    && filter != 5
                                    && filter != 6) {
                                  preview = snapshot;
                                  draw(false);
                                }
                              }));
              runOnUiThread(
                  () -> {
                    preview = null;
                    loading = false;
                    if (isDestroyed() || isFinishing()) return;
                    draw(false);
                    if (ok == 0) toast("暂时无法更新，已保留本地内容");
                  });
            })
        .start();
  }

  void pick(int k) {
    filter = k;
    limit = 25;
    draw(true);
  }

  void draw(boolean top) {
    int old = top || scroll == null ? 0 : scroll.getScrollY();
    screen.removeAllViews();
    reader = new Brief(p);
    bookmarks = decode(p.getString("saved", "[]"));
    LinearLayout bar = add(screen, box(false), FILL, 62, 0);
    pad(bar, 9, 0);
    if (settings || filter == 6)
      button(
          bar,
          5,
          FG,
          "返回",
          () -> {
            if (settings) {
              settings = false;
              draw(true);
            } else pick(-1);
          });
    else {
      ImageView icon = add(bar, new ImageView(this), 46, 42, 0);
      pad(icon, 4, 3);
      icon.setImageResource(R.drawable.logo);
    }
    TextView heading =
        add(
            bar,
            text(
                settings ? "推送设置" : filter == 5 ? "我的收藏" : filter == 6 ? "每日简报" : "GTNH 日报",
                21,
                FG,
                true),
            0,
            AUTO,
            0);
    heading.setSingleLine();
    heading.setEllipsize(TextUtils.TruncateAt.END);
    if (getResources().getConfiguration().screenWidthDp < 360) heading.setTextSize(16);
    pad(heading, 4, 0);
    if (!settings) {
      if (filter != 6 && filter != 5) button(bar, 13, FG, "搜索日志", this::search);
      if (filter != 6 && loading) {
        ProgressBar pb = add(bar, new ProgressBar(this), 44, 44, 0);
        pad(pb, 12, 12);
      } else if (filter != 6) button(bar, 1, MUTE, "刷新", this::sync);
      button(
          bar,
          filter == 5 ? 4 : 3,
          filter == 5 ? ORANGE : MUTE,
          "收藏列表",
          () -> pick(filter == 5 ? -1 : 5));
      button(
          bar,
          2,
          FG,
          "推送设置",
          () -> {
            settings = true;
            draw(true);
          });
    }
    scroll = add(screen, new ScrollView(this), FILL, FILL, 0);
    scroll.setVerticalScrollBarEnabled(false);
    content = box(true);
    content.setPadding(dp(16), dp(4), dp(16), dp(32));
    scroll.addView(content);
    if (settings) preferences();
    else if (filter == 6) digest();
    else home();
    ScrollView target = scroll;
    if (old > 0) target.post(() -> target.scrollTo(0, old));
  }

  void digest() {
    long when = p.getLong("digestTime", 0);
    if (when > 0) {
      label(content, stamp(when, "M 月 d 日   EEEE   HH:mm"), 15, ORANGE, true, 8);
      hint(p.getString("digestSummary", ""));
      List<Item> data = decode(p.getString("digest", "[]"));
      Set<String> ids = p.getStringSet("discordTimes", Collections.emptySet());
      for (Item x : decode(p.getString("feed4", "[]")))
        if (ids.contains(Long.toString(x.time))) data.add(x);
      reader.prioritize(data);
      for (Item x : Brief.highlights(data, 3)) {
        TextView t = label(content, Brief.compact(x), 14, ORANGE, true, 9);
        press(t, 0, 5, () -> detail(x));
      }

      int n = 0;
      for (Item x : data) {
        if (++n > limit) break;
        card(x);
      }
      if (n > limit)
        action(
            content,
            "加载更多",
            () -> {
              limit += 25;
              draw(false);
            });
    }
    action(content, "浏览全部动态", () -> pick(-1));
  }

  void home() {
    long now = System.currentTimeMillis();
    List<Item> all = preview != null ? preview : Store.items(p);
    Brief prefs = new Brief(p);
    if (filter == 5) {
      listRows(bookmarks, "我的书签", false);
      return;
    }
    List<Item> rows = new ArrayList<>();
    Set<String> repos = new LinkedHashSet<>();
    long start = now - DAY, end = now;
    if (day != null) {
      start = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
      end = day.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1;
    }
    String query = q.trim().toLowerCase(Locale.ROOT);
    for (Item x : all) {
      if (filter >= 0 && x.type != filter) continue;
      if ((day != null || query.isEmpty()) && (x.time < start || x.time > end)) continue;
      if (day == null && !query.isEmpty() && x.type != 4 && x.time < now - 30 * DAY) continue;
      if (!query.isEmpty() && !Brief.searchable(x).contains(query)) continue;
      if (unread && prefs.read.contains(key(x))) continue;

      if (follow && !prefs.accept(x)) continue;
      rows.add(x);
    }
    rows = Brief.collapse(rows);
    int[] totals = Brief.stats(rows);
    if (category >= 0) rows.removeIf(x -> Brief.category(x) != category);
    prefs.prioritize(rows);
    for (Item x : rows) if (x.type != 4) repos.add(Brief.mod(x));
    boolean blank = all.isEmpty() && p.getLong("updated", 0) == 0;
    String range = day == null ? (query.isEmpty() ? "过去 24 小时" : "近 30 天") : "当日记录";
    LinearLayout hero = add(content, box(true), FILL, AUTO, 0);
    hero.setBackground(new Art(0, 0));
    hero.setMinimumHeight(dp(128));
    hero.setOutlineProvider(
        new ViewOutlineProvider() {
          public void getOutline(View v, Outline o) {
            o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(17));
          }
        });
    hero.setClipToOutline(true);
    pad(hero, 16, 15);
    String dat =
        day == null
            ? stamp(now, "M 月 d 日  EEEE")
            : day.format(DateTimeFormatter.ofPattern("M 月 d 日  EEEE", Locale.CHINA));
    label(hero, dat, 13, 0xffffd8ab, true, 0);
    label(
        hero,
        blank ? "中文日报" : rows.size() + (filter == 4 ? " 条前瞻" : " 条更新"),
        27,
        0xfffffbef,
        true,
        6);
    label(
        hero,
        blank
            ? (loading ? "正在读取 GitHub…" : "等待首次同步")
            : range + (filter == 4 ? "" : "   ·   " + repos.size() + " 个仓库"),
        12,
        0xffdbe6f2,
        false,
        6);
    hero.setOnClickListener(v -> calendar());
    hero.setContentDescription("按日期查看历史日志");
    if (filter != 4) {

      LinearLayout numbers = add(content, box(false), FILL, AUTO, 10);
      for (int i = 0; i < 4; i++) {
        final int k = i;
        TextView num =
            add(
                numbers,
                text(
                    Brief.CATEGORIES[i] + " " + totals[i],
                    13,
                    category == i ? BG : kindColor(i),
                    true),
                0,
                38,
                0);
        num.setGravity(Gravity.CENTER);
        press(
            num,
            category == i ? kindColor(i) : PANEL,
            11,
            () -> {
              category = (category == k ? -1 : k);
              limit = 25;
              draw(true);
            });
        if (i < 3) add(numbers, new View(this), 6, 1, 0);
      }
    }
    HorizontalScrollView hs = add(content, new HorizontalScrollView(this), FILL, 51, 5);
    hs.setHorizontalScrollBarEnabled(false);
    LinearLayout tabs = box(false);
    hs.addView(tabs);
    for (int k : new int[] {-1, 0, 1, 4}) {
      String name = k == -1 ? "全部" : k == 0 ? "Daily 日志" : k == 1 ? "组织合并" : "Discord";
      TextView t =
          chip(
              tabs,
              name,
              k == filter,
              k == 4 ? PURPLE : ORANGE,
              () -> {
                category = -1;
                pick(k);
              });
      if (k == filter) hs.post(() -> hs.scrollTo(Math.max(0, t.getLeft() - dp(24)), 0));
    }
    if (filter == 4) discordPanel();
    if (filter != 4 && !Models.ready(this) && !Models.bundled(this)) downloadRow();
    if (loading && filter != 4 && !blank) hint("正在同步并翻译，已加载的记录可先阅读。");
    if (!loading && filter != 4) {
      for (int source = 0; source < 2; source++) {
        final int bit = 1 << source;
        if (filter != -1 && filter != source || (p.getInt("success", 0) & bit) != 0) continue;
        String name = source == 0 ? "Daily" : "组织合并";
        String error = p.getString("error" + source, "");
        String status = error.isEmpty() ? "尚未同步" : "同步失败 · " + error;
        TextView t = label(content, name + " " + status + "  ·  点此重试", 13, ORANGE, false, 5);
        pad(t, 4, 8);
        press(t, 0, 6, () -> sync(bit));
      }
    }
    if (filter == 0 && !loading && p.contains("sync0")) {
      List<Item> history = Store.records(p, 0);
      String message = "上次成功同步 " + stamp(p.getLong("sync0", 0), "M 月 d 日 HH:mm");
      if (!history.isEmpty()) {
        Item latest = history.get(0);
        message += "  ·  " + latest.tag.split(" · ", 2)[0];
        if (day == null && q.isEmpty() && latest.time < now - DAY) {
          TextView older =
              label(content, message + "\n近 24 小时无本地记录，查看上次构建  ›", 13, ORANGE, false, 5);
          pad(older, 4, 8);
          press(
              older,
              0,
              6,
              () -> {
                day =
                    Instant.ofEpochMilli(latest.time).atZone(ZoneId.systemDefault()).toLocalDate();
                unread = false;
                follow = false;
                category = -1;
                pick(0);
              });
        } else hint(message);
      } else hint(message);
    }
    if (!p.getBoolean("enabled", false) || !DailyJob.allowed(this)) {
      if (filter != 4) option("每天 " + hour() + " 接收简报", "开启", ORANGE, () -> enable(false));
    }
    if (filter != 4 && day == null && q.isEmpty() && category == -1 && !unread && !rows.isEmpty()) {
      LinearLayout panel = add(content, box(true), FILL, AUTO, 8);
      panel.setBackground(shape(PANEL, 15));
      pad(panel, 13, 12);
      LinearLayout head = add(panel, box(false), FILL, AUTO, 0);
      add(head, text("今日速览", 16, FG, true), 0, AUTO, 0);
      int hits = 0;
      for (Item x : rows) if (prefs.match(x)) hits++;
      add(
          head,
          text(hits == 0 ? "订阅管理  ›" : "★ " + hits + " 条关注  ›", 12, ORANGE, true),
          AUTO,
          AUTO,
          0);
      press(head, 0, 5, this::subscriptions);
      List<Item> picks = Brief.highlights(rows, 3);
      for (Item x : picks) {
        TextView t =
            label(panel, (prefs.match(x) ? "★ " : "") + Brief.compact(x), 13, FG, false, 7);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        pad(t, 1, 3);
        press(t, 0, 6, () -> detail(x));
      }
      if (totalsDC(rows) > 0) {
        TextView t = label(panel, "Discord · " + totalsDC(rows) + " 条特性前瞻  ›", 13, PURPLE, true, 8);
        press(t, 0, 6, () -> pick(4));
      }
    }
    if (filter == 1) hint("已合并的改动可能尚未进入 Daily 构建。");
    if (filter == 0) {
      TextView full = label(content, "在 GitHub 查看完整 Daily 日志  ↗", 13, ORANGE, true, 8);
      pad(full, 3, 6);
      press(
          full,
          0,
          6,
          () ->
              open(
                  "https://github.com/GTNewHorizons/DreamAssemblerXXL/tree/master/releases/changelogs/daily%20builds"));
    }
    if (filter != 4 && p.getBoolean("pending", false) && Models.ready(this) && !loading) {
      TextView t = label(content, "部分翻译待完成 · 点此重试", 13, ORANGE, false, 6);
      press(t, 0, 5, this::retranslate);
    }
    HorizontalScrollView tools = add(content, new HorizontalScrollView(this), FILL, 49, 7);
    tools.setHorizontalScrollBarEnabled(false);
    LinearLayout bar = box(false);
    tools.addView(bar);
    chip(bar, day == null ? "历史日期" : day.toString(), day != null, ORANGE, this::calendar);
    chip(
        bar,
        "未读",
        unread,
        GREEN,
        () -> {
          unread = !unread;
          limit = 25;
          draw(false);
        });
    if (filter != 4)
      chip(
          bar,
          "已订阅",
          follow,
          ORANGE,
          () -> {
            follow = !follow;
            limit = 25;
            draw(false);
          });
    chip(bar, "全标已读", false, MUTE, () -> markRange(currentRows));
    if (!q.isEmpty() || day != null || unread || category >= 0 || follow) {
      String active =
          (!q.isEmpty() ? "“" + Brief.clip(q, 20) + "”  " : "")
              + (category >= 0 ? Brief.CATEGORIES[category] + "  " : "");
      TextView reset = label(content, active + "清除筛选  ×", 13, ORANGE, true, 1);
      pad(reset, 5, 7);
      press(
          reset,
          0,
          5,
          () -> {
            resetFilters();
            draw(true);
          });
    }
    currentRows = rows;
    listRows(rows, filter == 4 ? "频道通知" : day != null ? "历史日志" : "更新详情", filter != 4);
    if (rows.isEmpty() && day != null && filter != 4) hint("日历显示本机已同步的记录，最多保留 30 天。");
  }

  List<Item> currentRows = Collections.emptyList();

  int totalsDC(List<Item> data) {
    int count = 0;
    for (Item x : data) if (x.type == 4) count++;
    return count;
  }

  int kindColor(int type) {
    return light
        ? new int[] {0xffa33822, GREEN, 0xff245ea0, 0xff845307, PURPLE}[type]
        : new int[] {0xffff987c, GREEN, 0xff83c6ff, 0xffe7cb82, PURPLE}[type];
  }

  TextView chip(LinearLayout parent, String title, boolean active, int color, Runnable f) {
    TextView v =
        add(
            parent,
            text(title, 13, active ? BG : color == PURPLE ? PURPLE : MUTE, true),
            AUTO,
            36,
            0);
    pad(v, 11, 0);
    press(v, active ? color : PANEL, 11, f);
    add(parent, new View(this), 6, 1, 0);
    return v;
  }

  void listRows(List<Item> rows, String title, boolean grouped) {
    LinearLayout h = add(content, box(false), FILL, AUTO, 9);
    add(h, text(title + " · " + rows.size(), 16, FG, true), 0, AUTO, 0);
    if (grouped) {
      TextView mode = add(h, text(byMod ? "按模组  ⇄" : "按时间  ⇄", 13, ORANGE, true), AUTO, 36, 0);
      pad(mode, 5, 0);
      press(
          mode,
          0,
          9,
          () -> {
            byMod = !byMod;
            p.edit().putBoolean("group", byMod).apply();
            limit = 25;
            draw(false);
          });
    }
    if (rows.isEmpty()) {
      hint(
          filter == 4
              ? "暂未收到匹配通知。"
              : filter == 5 ? "点击更新旁的书签即可收藏。" : loading ? "正在获取更新…" : "这段时间没有符合条件的记录。");
      return;
    }
    Map<String, List<Item>> groups = new LinkedHashMap<>();
    if (grouped && byMod) {
      for (Item x : rows) groups.computeIfAbsent(Brief.mod(x), k -> new ArrayList<>()).add(x);
    } else {
      List<Item> sorted = new ArrayList<>(rows);
      if (grouped) sorted.sort(NEWEST);
      groups.put("", sorted);
    }
    int n = 0;
    for (String name : groups.keySet()) {
      if (n >= limit) break;
      List<Item> list = groups.get(name);
      if (!name.isEmpty()) {
        LinearLayout hd = add(content, box(false), FILL, AUTO, 11);
        add(hd, text(Brief.label(name) + "   " + list.size(), 14, FG, true), 0, AUTO, 0);
        if (!name.equals("Discord")) {
          TextView sub = add(hd, text("订阅管理  ›", 12, MUTE, false), AUTO, 32, 0);
          press(sub, 0, 6, this::subscriptions);
        }
      }
      for (Item x : list) {
        if (n >= limit) break;
        card(x);
        n++;
      }
    }
    if (rows.size() > n)
      action(
          content,
          "加载更多",
          () -> {
            limit += 25;
            draw(false);
          });
  }

  void resetFilters() {
    q = "";
    day = null;
    unread = false;
    follow = false;
    category = -1;
    limit = 25;
  }

  void calendar() {
    LocalDate today = LocalDate.now(), at = day == null ? today : day;
    DatePickerDialog dialog =
        new DatePickerDialog(
            this,
            (v, y, m, d) -> {
              day = LocalDate.of(y, m + 1, d);
              limit = 25;
              draw(true);
            },
            at.getYear(),
            at.getMonthValue() - 1,
            at.getDayOfMonth());
    dialog
        .getDatePicker()
        .setMinDate(
            today.minusDays(29).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
    dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
    dialog.setButton(
        DialogInterface.BUTTON_NEUTRAL,
        "最近 24 小时",
        (d, w) -> {
          day = null;
          limit = 25;
          draw(true);
        });
    dialog.show();
  }

  void markRange(List<Item> rows) {
    if (rows.isEmpty()) {
      toast("没有可标记的记录");
      return;
    }
    Set<String> ids = new HashSet<>(reader.read);
    for (Item x : rows) ids.add(key(x));
    p.edit().putStringSet("read", ids).apply();
    draw(false);
    toast("已标记当前筛选结果");
  }

  void editText(
      String title,
      String initial,
      String hint,
      boolean multi,
      java.util.function.Consumer<String> save) {
    EditText field = new EditText(this);
    field.setText(initial);
    field.setHint(hint);
    field.setSingleLine(!multi);
    field.setMaxLines(multi ? 5 : 1);
    field.setSelection(initial.length());
    new AlertDialog.Builder(this)
        .setTitle(title)
        .setView(field)
        .setPositiveButton("确定", (d, w) -> save.accept(field.getText().toString().trim()))
        .setNegativeButton("取消", null)
        .setNeutralButton("清空", (d, w) -> save.accept(""))
        .show();
  }

  void search() {
    editText(
        "搜索日志",
        q,
        "模组、中文、原文或 PR 编号",
        false,
        value -> {
          q = value;
          limit = 25;
          draw(true);
        });
  }

  void keywords() {
    editText(
        "优先提醒关键词",
        p.getString("keywords", ""),
        "用逗号分隔，如 Mixin, ME Hatch, 蜜蜂",
        true,
        v -> {
          p.edit().putString("keywords", v).apply();
          draw(false);
        });
  }

  void subscriptions() {
    Set<String> selected = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    selected.addAll(reader.mods);
    TreeSet<String> pool = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    pool.addAll(Arrays.asList(Brief.DEFAULT_REPOS));
    pool.addAll(selected);
    for (Item x : Store.items(p)) if (x.type < 2) pool.add(Brief.mod(x));
    List<String> mods = new ArrayList<>(pool);
    String[] labels = new String[mods.size()];
    boolean[] checked = new boolean[mods.size()];
    for (int i = 0; i < labels.length; i++) {
      String m = mods.get(i);
      labels[i] = m.equals(Brief.label(m)) ? m : Brief.label(m) + "\n" + m;
      checked[i] = selected.contains(m);
    }
    new AlertDialog.Builder(this)
        .setTitle("模组订阅 · 不勾选即全部")
        .setMultiChoiceItems(
            labels,
            checked,
            (d, i, on) -> {
              if (on) selected.add(mods.get(i));
              else selected.remove(mods.get(i));
            })
        .setPositiveButton(
            "保存",
            (d, w) -> {
              p.edit().putStringSet("mods", new HashSet<>(selected)).apply();
              draw(false);
            })
        .setNeutralButton(
            "全部订阅",
            (d, w) -> {
              p.edit().remove("mods").apply();
              draw(false);
            })
        .setNegativeButton("取消", null)
        .show();
  }

  void downloadRow() {
    if (downloading) {
      TextView status = label(content, "正在准备翻译模型…", 14, ORANGE, true, 6);
      status.post(
          new Runnable() {
            public void run() {
              if (!downloading || !status.isAttachedToWindow()) return;
              status.setText(
                  Models.progress < 0 ? "正在连接下载源…" : "离线模型下载中   " + Models.progress + "%");
              status.postDelayed(this, 500);
            }
          });
      return;
    }
    option("离线中文翻译", "下载模型", ORANGE, this::modelPrompt);
  }

  void modelPrompt() {
    if (downloading) return;
    new AlertDialog.Builder(this)
        .setTitle("下载离线翻译模型")
        .setMessage(
            "将从 Hugging Face 下载约 108 MiB 的英译中模型并校验文件。建议使用"
                + " Wi-Fi。下载前可使用内置术语表，其他标题显示原文。若下载受限，可覆盖安装内置模型的通用版。")
        .setPositiveButton(
            "开始下载",
            (d, w) -> {
              downloading = true;
              draw(false);
              Context ctx = getApplicationContext();
              new Thread(
                      () -> {
                        boolean success;
                        try {
                          Models.prepare(ctx, true);
                          success = true;
                        } catch (Exception ex) {
                          success = false;
                        }
                        final boolean ok = success;
                        runOnUiThread(
                            () -> {
                              if (isDestroyed()) return;
                              downloading = false;
                              draw(false);
                              if (ok) {
                                toast("模型已就绪");
                                retranslate();
                              } else toast("下载未完成，请重试或安装通用版");
                            });
                      })
                  .start();
            })
        .setNegativeButton("稍后", null)
        .show();
  }

  void retranslate() {
    loading = true;
    draw(false);
    new Thread(
            () -> {
              Store.translateCached(getApplicationContext());
              runOnUiThread(
                  () -> {
                    if (!isDestroyed()) {
                      loading = false;
                      draw(false);
                    }
                  });
            })
        .start();
  }

  String key(Item x) {
    return x.type == 4 ? x.url + "@" + x.time : x.url;
  }

  void card(Item x) {
    LinearLayout card = add(content, box(true), FILL, AUTO, 11);
    card.setPadding(dp(14), dp(3), dp(13), dp(14));
    press(card, PANEL, 15, () -> detail(x));
    LinearLayout top = add(card, box(false), FILL, AUTO, 0);
    int col = COLORS[x.type];
    add(top, image(x.type == 4 ? 10 : 8 + x.type, col, 1), 19, 19, 0);
    String meta = x.type == 0 ? x.tag : (x.type == 1 ? "已合并" : NAMES[x.type]) + "  ·  " + x.tag;
    TextView tag = add(top, text(meta, 12, col, true), 0, AUTO, 0);
    tag.setMaxLines(2);
    tag.setEllipsize(TextUtils.TruncateAt.END);
    pad(tag, 6, 0);
    TextView relative = add(top, text(ago(x.time), 11, MUTE, false), AUTO, AUTO, 0);
    pad(relative, 4, 0);
    boolean saved = bookmarks.stream().anyMatch(b -> key(b).equals(key(x)));
    button(
        top,
        saved ? 4 : 3,
        saved ? ORANGE : MUTE,
        saved ? "取消收藏" : "收藏动态",
        () -> {
          if (saved) bookmarks.removeIf(b -> key(b).equals(key(x)));
          else bookmarks.add(0, x);
          p.edit().putString("saved", encode(bookmarks)).apply();
          draw(false);
        });
    boolean read = reader.read.contains(key(x));
    TextView title =
        label(
            card, (reader.match(x) ? "★ " : "") + Brief.heading(x), 16, read ? MUTE : FG, !read, 0);
    title.setMaxLines(3);
    title.setEllipsize(TextUtils.TruncateAt.END);
    String desc = x.detail;
    if ((x.type == 0 || x.type == 1)
        && x.url.contains("/pull/")
        && !x.title.equals(Chinese.PENDING)) {
      desc =
          "PR #"
              + x.url.substring(x.url.lastIndexOf('/') + 1)
              + "   ·   "
              + stamp(x.time, "MM 月 dd 日  HH:mm")
              + "   ·   查看原文";
    }
    if (x.type <= 1) {
      String number =
          x.url.contains("/pull/") ? "   ·   #" + x.url.substring(x.url.lastIndexOf('/') + 1) : "";
      desc = Brief.CATEGORIES[Brief.category(x)] + number + "   ·   " + (read ? "已读" : "未读");
      if (x.title.equals(Chinese.PENDING)) desc += "   ·   原文";
    }
    TextView d = label(card, desc, 13, MUTE, false, 6);
    d.setMaxLines(2);
    d.setEllipsize(TextUtils.TruncateAt.END);
  }

  void detail(Item x) {

    Set<String> ids = new HashSet<>(reader.read);
    ids.add(key(x));
    p.edit().putStringSet("read", ids).apply();
    List<String> terms =
        x.type < 2 && lexicon != null ? lexicon.find(x.detail) : Collections.emptyList();
    String body = x.tag + "  ·  " + stamp(x.time, "yyyy/MM/dd HH:mm");
    if (x.type < 2)
      body +=
          "\n"
              + Brief.CATEGORIES[Brief.category(x)]
              + "  ·  "
              + (x.type == 0 ? "已进入 Daily 构建" : "已合并，可能尚未进入构建");
    if (!x.detail.isEmpty() && !x.detail.equals(Brief.heading(x))) body += "\n\n" + x.detail;
    if (!terms.isEmpty()) body += "\n\n相关术语  " + String.join("、", terms);
    new AlertDialog.Builder(this)
        .setTitle(Brief.heading(x))
        .setMessage(body)
        .setPositiveButton(x.type == 4 ? "打开频道" : "查看原文", (d, w) -> open(x.url))
        .setNegativeButton("关闭", null)
        .setNeutralButton(
            "标为未读",
            (d, w) -> {
              Set<String> now = new HashSet<>(p.getStringSet("read", Collections.emptySet()));
              now.remove(key(x));
              p.edit().putStringSet("read", now).apply();
            })
        .setOnDismissListener(
            d -> {
              if (!isDestroyed()) draw(false);
            })
        .show();
  }

  void option(String name, String value, int col, Runnable tap) {
    LinearLayout row = add(content, box(false), FILL, AUTO, 8);
    pad(row, 14, 13);
    row.setMinimumHeight(dp(54));
    add(row, text(name, 15, FG, true), 0, AUTO, 0);
    add(row, text(value, 13, col, true), AUTO, AUTO, 0);
    add(row, image(6, col, 1), 19, 19, 0);
    press(row, PANEL, 12, tap);
  }

  void hint(String s) {
    TextView t = label(content, s, 13, MUTE, false, 9);
    t.setLineSpacing(dp(4), 1);
    pad(t, 3, 0);
  }

  void preferences() {
    boolean enabled = p.getBoolean("enabled", false);
    label(content, "每日简报", 16, ORANGE, true, 7);
    option(
        "每日通知",
        enabled ? (DailyJob.allowed(this) ? "已开启" : "权限未开") : "已关闭",
        enabled && DailyJob.allowed(this) ? GREEN : ORANGE,
        () -> {
          if (enabled) {
            p.edit().putBoolean("enabled", false).apply();
            DailyJob.reset(this);
            draw(false);
          } else enable(false);
        });
    option(
        "推送时间",
        hour(),
        ORANGE,
        () -> {
          int value = p.getInt("minutes", 540);
          new TimePickerDialog(
                  this,
                  (v, h, m) -> {
                    p.edit().putInt("minutes", h * 60 + m).apply();
                    if (!DailyJob.reset(this)) toast("系统未能安排推送，请重新开启");
                    draw(false);
                  },
                  value / 60,
                  value % 60,
                  true)
              .show();
        });
    option("发送测试通知", "立即测试", MUTE, () -> enable(true));
    if (!DailyJob.allowed(this)) option("系统通知权限", "去设置", ORANGE, this::notificationSettings);
    hint("按手机当地时间每天汇总一次。断网、省电或后台受限时可能延迟。首次汇总最近 24 小时，以后统计上次推送以来获取的新内容。");
    label(content, "我的关注", 16, ORANGE, true, 20);
    option(
        "模组订阅",
        reader.mods.isEmpty() ? "全部仓库" : reader.mods.size() + " 个仓库",
        ORANGE,
        this::subscriptions);
    option(
        "优先关键词",
        reader.words.isEmpty() ? "添加" : reader.words.size() + " 个",
        ORANGE,
        this::keywords);
    hint("关键词命中时，即使模组未勾选，也会加入当日简报并标星。只在已开启的来源中匹配。Discord 订阅单独管理。");
    label(content, "推送来源", 16, ORANGE, true, 21);
    int mask = p.getInt("mask", 3);
    for (int i = 0; i < 2; i++) {
      int k = i;
      boolean selected = (mask & (1 << i)) != 0;
      option(LABELS[i], selected ? "已选" : "未选", selected ? GREEN : MUTE, () -> toggle(k));
    }
    hint(
        "Daily 取自 DreamAssemblerXXL 发布的构建日志。组织合并收录 GTNewHorizons 各公开仓库已合并的 PR，可能尚未进入整合包。勾选项只影响推送。");
    discordPanel();
    label(content, "阅读与翻译", 16, ORANGE, true, 20);
    String[] themes = {"跟随系统", "浅色", "深色"};
    option(
        "主题",
        themes[p.getInt("theme", 0)],
        ORANGE,
        () ->
            new AlertDialog.Builder(this)
                .setTitle("主题")
                .setSingleChoiceItems(
                    themes,
                    p.getInt("theme", 0),
                    (d, i) -> {
                      d.dismiss();
                      p.edit().putInt("theme", i).apply();
                      recreate();
                    })
                .show());
    if (!Models.ready(this) && !Models.bundled(this)) downloadRow();
    else hint("离线翻译可用 · " + (lexicon == null ? 0 : lexicon.map.size()) + " 个术语");
    option(
        "查看术语表",
        "中英对照",
        MUTE,
        () -> {
          if (lexicon == null) return;
          List<String> lines = new ArrayList<>();
          for (String key : lexicon.map.keySet()) lines.add(key + "   ·   " + lexicon.map.get(key));
          new AlertDialog.Builder(this)
              .setTitle("GTNH 术语表")
              .setItems(lines.toArray(new String[0]), null)
              .setPositiveButton("关闭", null)
              .show();
        });
    hint("历史日期可查询已同步的近 30 天 GitHub 日志。Discord 在本机保留最近 60 条匹配通知。");
    label(content, "关于", 16, ORANGE, true, 22);
    hint(
        "GTNH 日报   v1.0.0   ·   非官方应用\n"
            + "图标与日志来源：GTNewHorizons。英译中由本地 OPUS-MT 模型和术语表完成，可能有误。点按条目查看原文。");
    option("GTNH 官网", "打开", MUTE, () -> open("https://www.gtnewhorizons.com/"));
  }

  void toggle(int k) {
    int mask = p.getInt("mask", 3) ^ (1 << k);
    if (mask == 0 || ((mask & 3) == 0 && !DiscordListener.active(this))) {
      toast("请至少保留一个可用来源");
      return;
    }
    p.edit().putInt("mask", mask).remove("since" + k).apply();
    DailyJob.reset(this);
    draw(false);
  }

  void discordPanel() {
    boolean on = (p.getInt("mask", 3) & 16) != 0;
    boolean access = DiscordListener.access(this);
    label(content, "Discord  ·  特性前瞻", 16, PURPLE, true, 18);
    option("#upcoming-features", "打开频道", PURPLE, () -> open(DiscordListener.link(p)));
    option(
        "纳入每日简报",
        on ? (access ? "已开启" : "等待授权") : "未开启",
        on && access ? GREEN : PURPLE,
        () -> {
          if (on && access) disableDiscord();
          else consent();
        });
    if (on && !access) option("取消订阅", "关闭", MUTE, this::disableDiscord);
    if (on || access) option("系统通知使用权", access ? "已授权" : "去授权", MUTE, this::listenerSettings);
    hint("在 Discord 中将这个频道的通知设置为「所有消息」，并开启手机推送。这里只汇总手机实际收到且能识别的频道通知，无法补抓历史消息。");
    if (on && access)
      hint(
          p.contains("sync4")
              ? "最近收到  " + stamp(p.getLong("sync4", 0), "M 月 d 日 HH:mm")
              : "已授权，等待第一条频道通知。");
    if (p.contains("feed4"))
      option(
          "清除频道记录",
          "含频道收藏",
          MUTE,
          () -> {
            new AlertDialog.Builder(this)
                .setTitle("清除本机的频道记录和相关收藏？")
                .setNegativeButton("取消", null)
                .setPositiveButton(
                    "清除",
                    (d, w) -> {
                      bookmarks.removeIf(x -> x.type == 4);
                      List<Item> remaining = decode(p.getString("digest", "[]"));
                      p.edit()
                          .remove("feed4")
                          .remove("sync4")
                          .remove("discordTimes")
                          .putString("digestSummary", Brief.summaryLine(remaining))
                          .putString("saved", encode(bookmarks))
                          .apply();
                      draw(false);
                    })
                .show();
          });
  }

  void disableDiscord() {
    int mask = p.getInt("mask", 3) & 3;
    if (mask == 0) {
      mask = 3;
      toast("已恢复 GitHub 日志");
    }
    p.edit().putInt("mask", mask).remove("since4").apply();
    DailyJob.reset(this);
    draw(false);
    if (DiscordListener.access(this))
      new AlertDialog.Builder(this)
          .setTitle("已停止汇总 Discord")
          .setMessage("可在系统设置中一并撤销通知使用权。")
          .setPositiveButton("去设置", (d, w) -> listenerSettings())
          .setNegativeButton("关闭", null)
          .show();
  }

  void consent() {
    new AlertDialog.Builder(this)
        .setTitle("在本机收集频道通知？")
        .setMessage(
            "Android 的通知使用权允许应用读取其他应用的通知。GTNH 日报只处理 Discord 中匹配 GTNH #upcoming-features 的通知。\n\n"
                + "仅在本机保存最近 60 条摘要和你主动收藏的条目，不上传通知内容。可随时停用和清除。拒绝授权不影响公开来源。")
        .setNegativeButton("取消", null)
        .setPositiveButton(
            "同意并开启",
            (d, w) -> {
              p.edit().putInt("mask", p.getInt("mask", 3) | 16).remove("since4").apply();
              if (!DiscordListener.access(this)) listenerSettings();
              draw(false);
            })
        .show();
  }

  void listenerSettings() {
    try {
      startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
    } catch (Exception e) {
      toast("请在系统设置中搜索「通知使用权」");
    }
  }

  void notificationSettings() {
    try {
      startActivity(
          new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
              .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
    } catch (Exception e) {
      toast("请在系统设置中允许 GTNH 日报发送通知");
    }
  }

  void enable(boolean test) {
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      pendingTest = test;
      requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 45);
      return;
    }
    if (!DailyJob.allowed(this)) {
      notificationSettings();
      return;
    }
    if (test) {
      boolean sent = DailyJob.post(this, true, p.getInt("mask", 3));
      toast(sent ? "测试通知已发送，请查看通知栏" : "请先允许通知");
      return;
    }
    p.edit().putBoolean("enabled", true).apply();
    if (!DailyJob.reset(this)) {
      p.edit().putBoolean("enabled", false).apply();
      toast("系统未能安排推送，请重试");
    } else toast("每日简报已开启，推送时间 " + hour());
    draw(false);
  }

  @Override
  public void onRequestPermissionsResult(int code, String[] keys, int[] result) {
    super.onRequestPermissionsResult(code, keys, result);
    if (code != 45) return;
    if (result.length > 0 && result[0] == 0) enable(pendingTest);
    else
      new AlertDialog.Builder(this)
          .setTitle("未开启系统通知")
          .setMessage("仍可打开应用阅读。可在系统设置里允许发送通知后重试。")
          .setPositiveButton("去设置", (d, w) -> notificationSettings())
          .setNegativeButton("稍后", null)
          .show();
  }
}
