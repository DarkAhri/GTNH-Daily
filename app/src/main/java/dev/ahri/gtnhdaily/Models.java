package dev.ahri.gtnhdaily;

import android.content.*;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;

final class Models {
  static final String URL =
      "https://huggingface.co/Xenova/opus-mt-en-zh/resolve/046f55aec303cdee3e0318604406d4df20f1e8ea/onnx/";
  static final String[] NAMES = {
    "encoder_model_quantized.onnx", "decoder_model_merged_quantized.onnx"
  };
  static final long[] LENGTH = {52899742L, 60212804L};
  static final String[] SHA = {
    "d3b7912bf6a9bd27e4c074c2df91d4ff3d5b4bc5f7f6c8d7cc9c805c98fbafee",
    "023be4f841f4c47cd65fffcbaa81c0d99d7f7e0138f7ba0e03fa220a4e688aff"
  };
  static volatile int progress = -1;
  static volatile boolean checked;

  static File dir(Context c) {
    return new File(c.getNoBackupFilesDir(), "opus1");
  }

  static boolean bundled(Context c) {
    try {
      return Arrays.asList(c.getAssets().list("")).contains(NAMES[0]);
    } catch (Exception e) {
      return false;
    }
  }

  static boolean ready(Context c) {
    for (int i = 0; i < 2; i++) if (new File(dir(c), NAMES[i]).length() != LENGTH[i]) return false;
    return true;
  }

  static boolean valid(File f, int i) throws Exception {
    if (f.length() != LENGTH[i]) return false;
    MessageDigest d = MessageDigest.getInstance("SHA-256");
    try (InputStream in = new FileInputStream(f)) {
      byte[] b = new byte[65536];
      int n;
      while ((n = in.read(b)) != -1) d.update(b, 0, n);
    }
    StringBuilder s = new StringBuilder();
    for (byte b : d.digest()) s.append(Integer.toHexString((b & 255) + 256).substring(1));
    return SHA[i].equals(s.toString());
  }

  static synchronized File prepare(Context c, boolean online) throws Exception {
    File dir = dir(c);
    if (checked && ready(c)) return dir;
    if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Directory");
    boolean included = bundled(c);
    if (!online && !included && !ready(c)) throw new IOException("Offline pack not installed");
    long start = 0;
    try {
      for (int i = 0; i < 2; i++) {
        File f = new File(dir, NAMES[i]), part = new File(dir, NAMES[i] + ".part");
        if (valid(f, i)) {
          start += LENGTH[i];
          continue;
        }
        if (f.exists()) f.delete();
        if (included) {
          try (InputStream in = c.getAssets().open(NAMES[i])) {
            copy(in, part, i, 0, start);
          }
        } else if (online) {
          if (part.length() >= LENGTH[i]) part.delete();
          HttpURLConnection conn = (HttpURLConnection) new URL(URL + NAMES[i]).openConnection();
          conn.setConnectTimeout(16000);
          conn.setReadTimeout(35000);
          conn.setRequestProperty("Accept-Encoding", "identity");
          if (part.length() > 0) conn.setRequestProperty("Range", "bytes=" + part.length() + "-");
          try {
            int status = conn.getResponseCode();
            if (status != 200 && status != 206) throw new IOException("HTTP " + status);
            try (InputStream in = conn.getInputStream()) {
              copy(in, part, i, status == 206 ? part.length() : 0, start);
            }
          } finally {
            conn.disconnect();
          }
        } else throw new IOException("Model unavailable");
        if (!valid(part, i)) {
          part.delete();
          throw new IOException("Checksum");
        }
        if (!part.renameTo(f)) throw new IOException("Install");
        start += LENGTH[i];
      }
      checked = true;
      return dir;
    } finally {
      progress = -1;
    }
  }

  static void copy(InputStream in, File f, int i, long size, long prior) throws Exception {
    try (OutputStream out = new FileOutputStream(f, size > 0)) {
      byte[] b = new byte[65536];
      int n;
      while ((n = in.read(b)) != -1) {
        size += n;
        if (size > LENGTH[i]) throw new IOException("Too large");
        out.write(b, 0, n);
        progress = (int) ((prior + size) * 100 / (LENGTH[0] + LENGTH[1]));
      }
      if (size != LENGTH[i]) throw new EOFException();
    }
  }
}
