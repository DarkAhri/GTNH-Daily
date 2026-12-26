package dev.ahri.gtnhdaily;

import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.text.Normalizer;
import java.util.*;

// Marian en -> zh. Viterbi segmentation over the exported unigram vocabulary.
final class LocalMT implements AutoCloseable {
  final OrtEnvironment env = OrtEnvironment.getEnvironment();
  final String[] pieces = new String[65001];
  final float[] score = new float[65001];
  final Map<String, Integer> ids = new HashMap<>();
  final OrtSession encoder, decoder;

  LocalMT(File dir, InputStream dictionary) throws Exception {
    try (BufferedReader r = new BufferedReader(new InputStreamReader(dictionary, "UTF-8"))) {
      for (int i = 0; i < pieces.length; i++) {
        String line = r.readLine();
        int tab = line.lastIndexOf('\t');
        pieces[i] = line.substring(0, tab);
        score[i] = Float.parseFloat(line.substring(tab + 1));
        if (i > 1 && i < 65000) ids.put(pieces[i], i);
      }
    }
    try (OrtSession.SessionOptions opt = new OrtSession.SessionOptions()) {
      opt.setIntraOpNumThreads(2);
      opt.setInterOpNumThreads(1);
      opt.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT);
      opt.setCPUArenaAllocator(false);
      encoder = env.createSession(new File(dir, "encoder_model_quantized.onnx").getPath(), opt);
      try {
        decoder =
            env.createSession(new File(dir, "decoder_model_merged_quantized.onnx").getPath(), opt);
      } catch (Exception e) {
        encoder.close();
        throw e;
      }
    }
  }

  long[] tokenize(String source) {
    String text =
        "▁" + Normalizer.normalize(source, Normalizer.Form.NFKC).trim().replaceAll("\\s+", "▁");
    int len = text.length();
    float[] best = new float[len + 1];
    Arrays.fill(best, Float.NEGATIVE_INFINITY);
    best[0] = 0;
    int[] previous = new int[len + 1], token = new int[len + 1];
    for (int i = 0; i < len; i++) {
      for (int end = i + 1; end <= Math.min(len, i + 16); end++) {
        Integer id = ids.get(text.substring(i, end));
        if (id == null && end != i + 1) continue;
        float value = best[i] + (id == null ? -30 : score[id]);
        if (value > best[end]) {
          best[end] = value;
          previous[end] = i;
          token[end] = id == null ? 1 : id;
        }
      }
    }
    ArrayList<Integer> reverse = new ArrayList<>();
    for (int i = len; i > 0; i = previous[i]) reverse.add(token[i]);
    int used = Math.min(reverse.size(), 110);
    long[] result = new long[used + 2];
    result[0] = 5; // >>cmn_Hans<<
    for (int i = 0; i < used; i++) result[i + 1] = reverse.get(reverse.size() - 1 - i);
    return result;
  }

  String translate(String source) throws Exception {
    long[] input = tokenize(source), mask = new long[input.length];
    Arrays.fill(mask, 1L);
    try (OnnxTensor text = OnnxTensor.createTensor(env, new long[][] {input});
        OnnxTensor attention = OnnxTensor.createTensor(env, new long[][] {mask});
        OnnxTensor empty =
            OnnxTensor.createTensor(env, FloatBuffer.allocate(0), new long[] {1, 8, 0, 64});
        OnnxTensor yes = OnnxTensor.createTensor(env, new boolean[] {true});
        OnnxTensor no = OnnxTensor.createTensor(env, new boolean[] {false})) {
      Map<String, OnnxTensor> enc = new HashMap<>();
      enc.put("input_ids", text);
      enc.put("attention_mask", attention);
      try (OrtSession.Result encoded = encoder.run(enc)) {
        OrtSession.Result first = null, last = null;
        try {
          Map<String, OnnxTensor> d = new HashMap<>();
          d.put("encoder_hidden_states", (OnnxTensor) encoded.get(0));
          d.put("encoder_attention_mask", attention);
          StringBuilder out = new StringBuilder();
          long current = 65000;
          for (int n = 0; n < Math.min(input.length * 3 + 6, 85); n++) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            d.put("use_cache_branch", n == 0 ? no : yes);
            for (int layer = 0; layer < 6; layer++)
              for (String side : new String[] {"decoder", "encoder"})
                for (String field : new String[] {"key", "value"}) {
                  String name = layer + "." + side + "." + field;
                  OrtSession.Result cache = side.equals("decoder") ? last : first;
                  d.put(
                      "past_key_values." + name,
                      cache == null ? empty : (OnnxTensor) cache.get("present." + name).get());
                }
            try (OnnxTensor word = OnnxTensor.createTensor(env, new long[][] {{current}})) {
              d.put("input_ids", word);
              OrtSession.Result next = decoder.run(d);
              if (first == null) first = next;
              if (last != null && last != first) last.close();
              last = next;
              FloatBuffer logits = ((OnnxTensor) next.get("logits").get()).getFloatBuffer();
              int winner = 0;
              float high = logits.get(0);
              for (int id = 2; id < 65000; id++) {
                float x = logits.get(id);
                if (x > high) {
                  high = x;
                  winner = id;
                }
              }
              if (winner == 0) break;
              current = winner;
              out.append(pieces[winner]);
              if (n >= 6 && out.toString().matches("(?s).*(.{1,12})\\1\\1\\1$")) break;
            }
          }
          return out.toString().replace('▁', ' ').trim().replaceAll("([一-鿿]) +(?=[一-鿿])", "$1");
        } finally {
          if (last != null && last != first) last.close();
          if (first != null) first.close();
        }
      }
    }
  }

  public void close() throws OrtException {
    try {
      encoder.close();
    } finally {
      decoder.close();
    }
  }
}
