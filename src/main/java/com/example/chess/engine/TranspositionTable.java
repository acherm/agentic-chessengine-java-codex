package com.example.chess.engine;

public final class TranspositionTable {
    public static final byte BOUND_EXACT = 0;
    public static final byte BOUND_LOWER = 1;
    public static final byte BOUND_UPPER = 2;

    private final long[] keys;
    private final int[] depths;
    private final int[] scores;
    private final byte[] bounds;
    private final int[] packedMoves;
    private final int mask;

    public TranspositionTable(int megabytes) {
        if (megabytes <= 0) {
            megabytes = 1;
        }

        long budgetBytes = megabytes * 1024L * 1024L;
        int entryBytes = Long.BYTES + Integer.BYTES + Integer.BYTES + 1 + Integer.BYTES;

        int size = 1;
        while ((long) size * entryBytes * 2L <= budgetBytes) {
            size <<= 1;
        }

        this.keys = new long[size];
        this.depths = new int[size];
        this.scores = new int[size];
        this.bounds = new byte[size];
        this.packedMoves = new int[size];
        this.mask = size - 1;
    }

    public int index(long key) {
        return ((int) key) & mask;
    }

    public boolean has(int index, long key) {
        return keys[index] == key;
    }

    public int depthAt(int index) {
        return depths[index];
    }

    public int scoreAt(int index) {
        return scores[index];
    }

    public byte boundAt(int index) {
        return bounds[index];
    }

    public Move moveAt(int index) {
        int packed = packedMoves[index];
        if (packed == 0) {
            return null;
        }

        int from = packed & 63;
        int to = (packed >>> 6) & 63;
        int promotion = (packed >>> 12) & 7;
        int flags = (packed >>> 15) & 63;

        return new Move(from, to, promotion, flags);
    }

    public void store(long key, int depth, int score, byte bound, Move move) {
        int index = index(key);

        // Prefer deeper entries and exact bounds for equal depth.
        if (keys[index] == key) {
            if (depth < depths[index]) {
                return;
            }
            if (depth == depths[index] && bounds[index] == BOUND_EXACT && bound != BOUND_EXACT) {
                return;
            }
        }

        keys[index] = key;
        depths[index] = depth;
        scores[index] = score;
        bounds[index] = bound;
        packedMoves[index] = packMove(move);
    }

    public void clear() {
        for (int i = 0; i < keys.length; i++) {
            keys[i] = 0L;
            depths[i] = 0;
            scores[i] = 0;
            bounds[i] = 0;
            packedMoves[i] = 0;
        }
    }

    private static int packMove(Move move) {
        if (move == null) {
            return 0;
        }

        int packed = 0;
        packed |= move.from & 63;
        packed |= (move.to & 63) << 6;
        packed |= (move.promotion & 7) << 12;
        packed |= (move.flags & 63) << 15;
        return packed;
    }
}
