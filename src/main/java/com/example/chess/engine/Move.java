package com.example.chess.engine;

public final class Move {
    public static final int FLAG_CAPTURE = 1;
    public static final int FLAG_EN_PASSANT = 1 << 1;
    public static final int FLAG_CASTLE = 1 << 2;
    public static final int FLAG_PAWN_DOUBLE = 1 << 3;
    public static final int FLAG_PROMOTION = 1 << 4;

    public final int from;
    public final int to;
    public final int promotion;
    public final int flags;

    public Move(int from, int to, int promotion, int flags) {
        this.from = from;
        this.to = to;
        this.promotion = promotion;
        this.flags = flags;
    }

    public boolean isCapture() {
        return (flags & FLAG_CAPTURE) != 0;
    }

    public boolean isEnPassant() {
        return (flags & FLAG_EN_PASSANT) != 0;
    }

    public boolean isCastle() {
        return (flags & FLAG_CASTLE) != 0;
    }

    public boolean isPawnDouble() {
        return (flags & FLAG_PAWN_DOUBLE) != 0;
    }

    public boolean isPromotion() {
        return (flags & FLAG_PROMOTION) != 0;
    }

    public String toUci() {
        StringBuilder sb = new StringBuilder(5);
        sb.append(Square.toString(from));
        sb.append(Square.toString(to));
        if (isPromotion()) {
            sb.append(Piece.promotionToChar(promotion));
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return toUci();
    }
}
