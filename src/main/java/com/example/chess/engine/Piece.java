package com.example.chess.engine;

public final class Piece {
    public static final int EMPTY = 0;

    public static final int PAWN = 1;
    public static final int KNIGHT = 2;
    public static final int BISHOP = 3;
    public static final int ROOK = 4;
    public static final int QUEEN = 5;
    public static final int KING = 6;

    private Piece() {
    }

    public static int colorOf(int piece) {
        if (piece > 0) {
            return 1;
        }
        if (piece < 0) {
            return -1;
        }
        return 0;
    }

    public static int typeOf(int piece) {
        return Math.abs(piece);
    }

    public static int make(int color, int type) {
        return color > 0 ? type : -type;
    }

    public static int materialValue(int type) {
        switch (type) {
            case PAWN:
                return 100;
            case KNIGHT:
                return 320;
            case BISHOP:
                return 330;
            case ROOK:
                return 500;
            case QUEEN:
                return 900;
            case KING:
                return 0;
            default:
                return 0;
        }
    }

    public static char toFenChar(int piece) {
        int type = typeOf(piece);
        char c;
        switch (type) {
            case PAWN:
                c = 'p';
                break;
            case KNIGHT:
                c = 'n';
                break;
            case BISHOP:
                c = 'b';
                break;
            case ROOK:
                c = 'r';
                break;
            case QUEEN:
                c = 'q';
                break;
            case KING:
                c = 'k';
                break;
            default:
                c = ' ';
                break;
        }
        if (piece > 0) {
            return Character.toUpperCase(c);
        }
        return c;
    }

    public static int fromFenChar(char c) {
        int color = Character.isUpperCase(c) ? 1 : -1;
        char lower = Character.toLowerCase(c);
        int type;
        switch (lower) {
            case 'p':
                type = PAWN;
                break;
            case 'n':
                type = KNIGHT;
                break;
            case 'b':
                type = BISHOP;
                break;
            case 'r':
                type = ROOK;
                break;
            case 'q':
                type = QUEEN;
                break;
            case 'k':
                type = KING;
                break;
            default:
                type = 0;
                break;
        }
        if (type == 0) {
            throw new IllegalArgumentException("Invalid FEN piece char: " + c);
        }
        return make(color, type);
    }

    public static char promotionToChar(int pieceType) {
        switch (pieceType) {
            case KNIGHT:
                return 'n';
            case BISHOP:
                return 'b';
            case ROOK:
                return 'r';
            case QUEEN:
            default:
                return 'q';
        }
    }

    public static int promotionFromChar(char c) {
        switch (Character.toLowerCase(c)) {
            case 'n':
                return KNIGHT;
            case 'b':
                return BISHOP;
            case 'r':
                return ROOK;
            case 'q':
            default:
                return QUEEN;
        }
    }
}
