package com.example.chess.engine;

public final class Square {
    private Square() {
    }

    public static final int A1 = 0;
    public static final int B1 = 1;
    public static final int C1 = 2;
    public static final int D1 = 3;
    public static final int E1 = 4;
    public static final int F1 = 5;
    public static final int G1 = 6;
    public static final int H1 = 7;

    public static final int A8 = 56;
    public static final int B8 = 57;
    public static final int C8 = 58;
    public static final int D8 = 59;
    public static final int E8 = 60;
    public static final int F8 = 61;
    public static final int G8 = 62;
    public static final int H8 = 63;

    public static int fileOf(int square) {
        return square & 7;
    }

    public static int rankOf(int square) {
        return square >>> 3;
    }

    public static boolean isOnBoard(int file, int rank) {
        return file >= 0 && file < 8 && rank >= 0 && rank < 8;
    }

    public static int fromFileRank(int file, int rank) {
        return (rank << 3) | file;
    }

    public static String toString(int square) {
        int file = fileOf(square);
        int rank = rankOf(square);
        return "" + (char) ('a' + file) + (char) ('1' + rank);
    }

    public static int fromString(String coordinate) {
        if (coordinate == null || coordinate.length() != 2) {
            throw new IllegalArgumentException("Invalid coordinate: " + coordinate);
        }
        int file = coordinate.charAt(0) - 'a';
        int rank = coordinate.charAt(1) - '1';
        if (!isOnBoard(file, rank)) {
            throw new IllegalArgumentException("Invalid coordinate: " + coordinate);
        }
        return fromFileRank(file, rank);
    }

    public static int mirrorForBlack(int square) {
        return square ^ 56;
    }
}
