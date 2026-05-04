package com.example.chess.engine;

public final class SearchLimits {
    public final int maxDepth;
    public final long maxTimeMillis;

    public SearchLimits(int maxDepth, long maxTimeMillis) {
        this.maxDepth = maxDepth;
        this.maxTimeMillis = maxTimeMillis;
    }

    public static SearchLimits fixedDepth(int depth) {
        return new SearchLimits(depth, -1);
    }

    public static SearchLimits moveTime(long millis) {
        return new SearchLimits(64, millis);
    }
}
