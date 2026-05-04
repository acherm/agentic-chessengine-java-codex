package com.example.chess.engine;

public final class Undo {
    public int movedPiece;
    public int capturedPiece;

    public int castlingRights;
    public int enPassantSquare;
    public int halfmoveClock;
    public int fullmoveNumber;

    public int whiteKingSquare;
    public int blackKingSquare;
    public long zobristKey;
}
