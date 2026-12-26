package dev.ahri.gtnhdaily;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.util.Random;

final class Art extends Drawable {
  final Paint p = new Paint();
  final int symbol, ink;

  Art(int symbol, int color) {
    this.symbol = symbol;
    ink = color;
  }

  public void setAlpha(int a) {
    p.setAlpha(a);
  }

  public void setColorFilter(ColorFilter f) {
    p.setColorFilter(f);
  }

  public int getOpacity() {
    return PixelFormat.TRANSLUCENT;
  }

  void rect(Canvas c, int x, int y, int w, int h, int col) {
    p.setColor(col);
    c.drawRect(x, y, x + w, y + h, p);
  }

  void line(Canvas c, float... coords) {
    Path path = new Path();
    path.moveTo(coords[0], coords[1]);
    for (int i = 2; i < coords.length; i += 2) path.lineTo(coords[i], coords[i + 1]);
    c.drawPath(path, p);
  }

  public void draw(Canvas c) {
    Rect r = getBounds();
    c.save();
    c.translate(r.left, r.top);
    if (symbol == 0) {
      c.scale(r.width() / 192f, r.height() / 80f);
      landscape(c);
    } else {
      c.scale(r.width() / 24f, r.height() / 24f);
      p.setColor(ink);
      p.setAntiAlias(true);
      p.setStrokeWidth(1.9f);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeJoin(Paint.Join.ROUND);
      p.setStrokeCap(Paint.Cap.ROUND);
      switch (symbol) {
        case 1:
          c.drawArc(4, 4, 20, 20, 39, 274, false, p);
          line(c, 13, 7, 19, 7, 19, 1.8f);
          break;
        case 2:
          line(c, 4, 7, 7, 7);
          line(c, 13, 7, 21, 7);
          line(c, 4, 17, 12, 17);
          line(c, 18, 17, 21, 17);
          c.drawCircle(10, 7, 2.8f, p);
          c.drawCircle(15, 17, 2.8f, p);
          break;
        case 3:
        case 4:
          if (symbol == 4) p.setStyle(Paint.Style.FILL_AND_STROKE);
          line(c, 5, 21, 5, 4, 6, 3, 18, 3, 19, 4, 19, 21, 12, 16, 5, 21);
          break;
        case 5:
          line(c, 20, 12, 4, 12, 11, 5);
          line(c, 4, 12, 11, 19);
          break;
        case 6:
          line(c, 9, 5, 16, 12, 9, 19);
          break;
        case 7:
          line(c, 4, 12, 10, 18, 20, 6);
          break;
        case 8:
          line(c, 3, 7, 12, 2, 21, 7, 12, 12, 3, 7, 3, 17, 12, 22, 21, 17, 21, 7);
          line(c, 12, 12, 12, 22);
          break;
        case 9:
          line(c, 14, 2, 4, 14, 11, 14, 10, 22, 20, 10, 13, 10, 14, 2);
          break;
        case 10:
          line(c, 3, 4, 21, 4, 21, 17, 11, 17, 5, 21, 5, 17, 3, 17, 3, 4);
          line(c, 8, 9, 16, 9);
          line(c, 8, 12, 13, 12);
          break;
        case 11:
          line(
              c, 12, 6, 8, 4, 2, 4, 2, 18, 8, 18, 12, 20, 16, 18, 22, 18, 22, 4, 16, 4, 12, 6, 12,
              20);
          break;
        case 13:
          c.drawCircle(10, 10, 6.5f, p);
          line(c, 15, 15, 21, 21);
          break;
        case 12:
          c.drawArc(6, 4, 18, 16, 180, 180, false, p);
          line(c, 6, 10, 6, 13, 4, 17, 20, 17, 18, 13, 18, 10);
          line(c, 11, 20, 13, 20);
          break;
      }
    }
    c.restore();
  }

  void landscape(Canvas c) {
    p.setAntiAlias(false);
    p.setStyle(Paint.Style.FILL);
    p.setShader(
        new LinearGradient(
            0,
            0,
            0,
            68,
            new int[] {0xff263356, 0xff785071, 0xffe8815b, 0xffffc46a},
            new float[] {0, .42f, .72f, 1},
            Shader.TileMode.CLAMP));
    c.drawRect(0, 0, 192, 80, p);
    p.setShader(null);
    Random random = new Random(1710);
    for (int i = 0; i < 65; i++) rect(c, random.nextInt(192), random.nextInt(35), 1, 1, 0x8bffeed6);
    for (int y = -16; y <= 16; y++) {
      int x = (int) Math.round(Math.sqrt(270 - y * y) / 2) * 2;
      rect(c, 137 - x, 39 + y, 2 * x, 1, y > 7 ? 0xffffc560 : 0xffffdd83);
    }
    for (int i = 0; i < 22; i++)
      rect(
          c,
          45 + random.nextInt(146),
          26 + random.nextInt(22),
          4 + random.nextInt(26),
          1 + random.nextInt(2),
          0x6ad37670);
    for (int layer = 0; layer < 2; layer++) {
      int h = 47 + layer * 10;
      for (int x = 0; x < 192; x += 2) {
        h = Math.min(59 + layer * 9, Math.max(42 + layer * 9, h + random.nextInt(5) - 2));
        rect(c, x, h, 2, 80 - h, layer == 0 ? 0xffa0595b : 0xff604259);
      }
    }
    int iron = 0xff1b2230, steel = 0xff3c3546, edge = 0xffa9634a, light = 0xffffb859;
    for (int i = 0; i < 26; i++) {
      int x = 72 + random.nextInt(120), h = 50 + random.nextInt(18);
      rect(c, x, h, 5, 78 - h, steel);
      rect(c, x, h, 1, 78 - h, edge);
    }
    for (int i = 0; i < 4; i++) {
      int x = new int[] {108, 151, 166, 178}[i], y = new int[] {36, 25, 15, 30}[i];
      for (int j = 0; j < 8; j++) {
        int size = 2 + j;
        rect(c, x + 1 + j * 2, y - 4 - 2 * j, size + 3, size / 2 + 1, 0x60483c57);
      }
      rect(c, x, y, 6, 64 - y, iron);
      rect(c, x, y, 1, 62 - y, edge);
      for (int j = 0; j < 3; j++) rect(c, x, y + j * 6, 6, 2, 0xffae5542);
      rect(c, x - 1, y, 8, 2, iron);
      rect(c, x - 1, y, 2, 1, light);
    }
    for (int i = 0; i < 4; i++) {
      int x = 124 + i * 15;
      rect(c, x, 46, 17, 2, iron);
      rect(c, x, 51, 17, 1, iron);
      for (int j = 0; j < 4; j++) rect(c, x + j * 4, 43, 1, 4, iron);
      rect(c, x, 43, 16, 1, iron);
      rect(c, x, 48, 2, 21, iron);
    }
    for (int i = 0; i < 7; i++) {
      int x = 90 + i * 15, y = new int[] {64, 57, 53, 58, 49, 41, 54}[i];
      rect(c, x, y, 16, 80 - y, iron);
      rect(c, x, y, 1, 80 - y, edge);
      rect(c, x - 1, y, 18, 2, steel);
      rect(c, x + 3, y - 3, 7, 3, iron);
      for (int j = 0; j < 3; j++)
        for (int k = 0; k < 3; k++)
          rect(c, x + 3 + j * 4, y + 4 + k * 5, 2, 3, random.nextBoolean() ? light : 0xff614049);
    }
    for (int x = 62; x < 192; x += 6) {
      rect(c, x, 69, 2, 11, 0xff111925);
      rect(c, x, 69, 6, 2, 0xff111925);
    }
    rect(c, 0, 75, 192, 5, 0xff101923);
    p.setShader(
        new LinearGradient(
            0,
            0,
            142,
            0,
            new int[] {0xff182532, 0xf21b2734, 0x991b2734, 0x001b2734},
            new float[] {0, .38f, .63f, 1},
            Shader.TileMode.CLAMP));
    c.drawRect(0, 0, 192, 80, p);
    p.setShader(null);
  }
}
