package com.example.chess.engine;

public final class Evaluator {
    private static final int[] PAWN_PST = {
         0,   0,   0,   0,   0,   0,   0,   0,
        50,  50,  50,  50,  50,  50,  50,  50,
        10,  10,  20,  30,  30,  20,  10,  10,
         5,   5,  10,  25,  25,  10,   5,   5,
         0,   0,   0,  20,  20,   0,   0,   0,
         5,  -5, -10,   0,   0, -10,  -5,   5,
         5,  10,  10, -20, -20,  10,  10,   5,
         0,   0,   0,   0,   0,   0,   0,   0
    };

    private static final int[] KNIGHT_PST = {
       -50, -40, -30, -30, -30, -30, -40, -50,
       -40, -20,   0,   5,   5,   0, -20, -40,
       -30,   5,  10,  15,  15,  10,   5, -30,
       -30,   0,  15,  20,  20,  15,   0, -30,
       -30,   5,  15,  20,  20,  15,   5, -30,
       -30,   0,  10,  15,  15,  10,   0, -30,
       -40, -20,   0,   0,   0,   0, -20, -40,
       -50, -40, -30, -30, -30, -30, -40, -50
    };

    private static final int[] BISHOP_PST = {
       -20, -10, -10, -10, -10, -10, -10, -20,
       -10,   0,   0,   0,   0,   0,   0, -10,
       -10,   0,   5,  10,  10,   5,   0, -10,
       -10,   5,   5,  10,  10,   5,   5, -10,
       -10,   0,  10,  10,  10,  10,   0, -10,
       -10,  10,  10,  10,  10,  10,  10, -10,
       -10,   5,   0,   0,   0,   0,   5, -10,
       -20, -10, -10, -10, -10, -10, -10, -20
    };

    private static final int[] ROOK_PST = {
         0,   0,   0,   5,   5,   0,   0,   0,
        -5,   0,   0,   0,   0,   0,   0,  -5,
        -5,   0,   0,   0,   0,   0,   0,  -5,
        -5,   0,   0,   0,   0,   0,   0,  -5,
        -5,   0,   0,   0,   0,   0,   0,  -5,
        -5,   0,   0,   0,   0,   0,   0,  -5,
         5,  10,  10,  10,  10,  10,  10,   5,
         0,   0,   0,   0,   0,   0,   0,   0
    };

    private static final int[] QUEEN_PST = {
       -20, -10, -10,  -5,  -5, -10, -10, -20,
       -10,   0,   0,   0,   0,   0,   0, -10,
       -10,   0,   5,   5,   5,   5,   0, -10,
        -5,   0,   5,   5,   5,   5,   0,  -5,
         0,   0,   5,   5,   5,   5,   0,  -5,
       -10,   5,   5,   5,   5,   5,   0, -10,
       -10,   0,   5,   0,   0,   0,   0, -10,
       -20, -10, -10,  -5,  -5, -10, -10, -20
    };

    private static final int[] KING_PST = {
       -30, -40, -40, -50, -50, -40, -40, -30,
       -30, -40, -40, -50, -50, -40, -40, -30,
       -30, -40, -40, -50, -50, -40, -40, -30,
       -30, -40, -40, -50, -50, -40, -40, -30,
       -20, -30, -30, -40, -40, -30, -30, -20,
       -10, -20, -20, -20, -20, -20, -20, -10,
        20,  20,   0,   0,   0,   0,  20,  20,
        20,  30,  10,   0,   0,  10,  30,  20
    };

    public int evaluate(Board board) {
        int white = 0;
        int black = 0;

        for (int square = 0; square < 64; square++) {
            int piece = board.pieceAt(square);
            if (piece == Piece.EMPTY) {
                continue;
            }

            int type = Piece.typeOf(piece);
            int material = Piece.materialValue(type);
            int pst = pieceSquareBonus(type, piece > 0 ? square : Square.mirrorForBlack(square));

            if (piece > 0) {
                white += material + pst;
            } else {
                black += material + pst;
            }
        }

        int score = white - black;
        return board.sideToMove() == 1 ? score : -score;
    }

    private int pieceSquareBonus(int pieceType, int square) {
        switch (pieceType) {
            case Piece.PAWN:
                return PAWN_PST[square];
            case Piece.KNIGHT:
                return KNIGHT_PST[square];
            case Piece.BISHOP:
                return BISHOP_PST[square];
            case Piece.ROOK:
                return ROOK_PST[square];
            case Piece.QUEEN:
                return QUEEN_PST[square];
            case Piece.KING:
                return KING_PST[square];
            default:
                return 0;
        }
    }
}
