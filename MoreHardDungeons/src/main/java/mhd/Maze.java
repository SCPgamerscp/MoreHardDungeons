package mhd;

import java.util.Random;

/** One spanning tree per floor. Edge order is N,E,S,W. */
final class Maze {
  final int[] exits = new int[25];
  static final int[] STEP = {-5, 1, 5, -1};
  final Random random;
  int length;

  Maze(long seed, int start, int end) {
    random = new Random(seed);
    for (int attempt = 0; attempt < 128; attempt++) {
      java.util.Arrays.fill(exits, 0);
      visit(start, end, 0);
      if (length >= 12) return;
    }
    // Deterministic fallback for unusually short random routes.
    java.util.Arrays.fill(exits, 0);
    for (int r = 0; r < 5; r++) {
      for (int col = 0; col < 4; col++) connect(r * 5 + col, 1);
      if (r < 4) connect(r * 5 + ((r & 1) == 0 ? 4 : 0), 2);
    }
    length = 20;
  }

  private void visit(int room, int end, int depth) {
    if (room == end) length = depth;
    int[] order = {0, 1, 2, 3};
    for (int i = 3; i >= 0; i--) {
      int idx = random.nextInt(i + 1), dir = order[idx];
      order[idx] = order[i];
      int n = room + STEP[dir];
      if (n < 0 || n >= 25 || Math.abs(room % 5 - n % 5) > 1 || exits[n] != 0) continue;
      connect(room, dir);
      visit(n, end, depth + 1);
    }
  }

  private void connect(int i, int d) {
    exits[i] |= 1 << d;
    exits[i + STEP[d]] |= 1 << ((d + 2) % 4);
  }

  boolean open(int room, int dir) {
    return (exits[room] & (1 << dir)) != 0;
  }
}
