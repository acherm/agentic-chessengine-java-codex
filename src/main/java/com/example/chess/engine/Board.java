package com.example.chess.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

public final class Board {
    public static final String STARTPOS_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    public static final int CASTLE_WHITE_KING = 1;
    public static final int CASTLE_WHITE_QUEEN = 1 << 1;
    public static final int CASTLE_BLACK_KING = 1 << 2;
    public static final int CASTLE_BLACK_QUEEN = 1 << 3;

    private static final int[][] KNIGHT_JUMPS = {
        {1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}
    };

    private static final int[][] KING_STEPS = {
        {1, 1}, {1, 0}, {1, -1}, {0, 1}, {0, -1}, {-1, 1}, {-1, 0}, {-1, -1}
    };

    private static final int[][] BISHOP_DIRECTIONS = {
        {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    private static final int[][] ROOK_DIRECTIONS = {
        {1, 0}, {-1, 0}, {0, 1}, {0, -1}
    };

    private static final long[][] ZOBRIST_PIECE = new long[12][64];
    private static final long[] ZOBRIST_CASTLING = new long[16];
    private static final long[] ZOBRIST_EN_PASSANT_FILE = new long[8];
    private static final long ZOBRIST_SIDE;

    static {
        SplittableRandom random = new SplittableRandom(0x1234ABCD5678EF90L);

        for (int pieceIndex = 0; pieceIndex < ZOBRIST_PIECE.length; pieceIndex++) {
            for (int square = 0; square < 64; square++) {
                ZOBRIST_PIECE[pieceIndex][square] = random.nextLong();
            }
        }

        for (int i = 0; i < ZOBRIST_CASTLING.length; i++) {
            ZOBRIST_CASTLING[i] = random.nextLong();
        }

        for (int file = 0; file < ZOBRIST_EN_PASSANT_FILE.length; file++) {
            ZOBRIST_EN_PASSANT_FILE[file] = random.nextLong();
        }

        ZOBRIST_SIDE = random.nextLong();
    }

    private final int[] squares;
    private int sideToMove;
    private int castlingRights;
    private int enPassantSquare;
    private int halfmoveClock;
    private int fullmoveNumber;
    private long zobristKey;

    private int whiteKingSquare;
    private int blackKingSquare;

    public Board() {
        this.squares = new int[64];
        setFromFen(STARTPOS_FEN);
    }

    private Board(int[] squares,
                  int sideToMove,
                  int castlingRights,
                  int enPassantSquare,
                  int halfmoveClock,
                  int fullmoveNumber,
                  int whiteKingSquare,
                  int blackKingSquare,
                  long zobristKey) {
        this.squares = squares;
        this.sideToMove = sideToMove;
        this.castlingRights = castlingRights;
        this.enPassantSquare = enPassantSquare;
        this.halfmoveClock = halfmoveClock;
        this.fullmoveNumber = fullmoveNumber;
        this.whiteKingSquare = whiteKingSquare;
        this.blackKingSquare = blackKingSquare;
        this.zobristKey = zobristKey;
    }

    public Board copy() {
        return new Board(
            Arrays.copyOf(squares, squares.length),
            sideToMove,
            castlingRights,
            enPassantSquare,
            halfmoveClock,
            fullmoveNumber,
            whiteKingSquare,
            blackKingSquare,
            zobristKey
        );
    }

    public int sideToMove() {
        return sideToMove;
    }

    public int castlingRights() {
        return castlingRights;
    }

    public int enPassantSquare() {
        return enPassantSquare;
    }

    public int halfmoveClock() {
        return halfmoveClock;
    }

    public int fullmoveNumber() {
        return fullmoveNumber;
    }

    public long positionKey() {
        return zobristKey;
    }

    public int pieceAt(int square) {
        return squares[square];
    }

    public void resetToStartPosition() {
        setFromFen(STARTPOS_FEN);
    }

    public void setFromFen(String fen) {
        if (fen == null || fen.isBlank()) {
            throw new IllegalArgumentException("FEN is empty");
        }

        String[] parts = fen.trim().split("\\s+");
        if (parts.length < 4) {
            throw new IllegalArgumentException("Invalid FEN: " + fen);
        }

        Arrays.fill(squares, Piece.EMPTY);

        String[] rankParts = parts[0].split("/");
        if (rankParts.length != 8) {
            throw new IllegalArgumentException("Invalid FEN board: " + parts[0]);
        }

        for (int fenRank = 0; fenRank < 8; fenRank++) {
            String rankString = rankParts[fenRank];
            int boardRank = 7 - fenRank;
            int file = 0;
            for (int i = 0; i < rankString.length(); i++) {
                char c = rankString.charAt(i);
                if (Character.isDigit(c)) {
                    file += c - '0';
                } else {
                    if (!Square.isOnBoard(file, boardRank)) {
                        throw new IllegalArgumentException("Invalid FEN square in: " + fen);
                    }
                    squares[Square.fromFileRank(file, boardRank)] = Piece.fromFenChar(c);
                    file++;
                }
            }
            if (file != 8) {
                throw new IllegalArgumentException("Invalid FEN rank width in: " + fen);
            }
        }

        if ("w".equals(parts[1])) {
            sideToMove = 1;
        } else if ("b".equals(parts[1])) {
            sideToMove = -1;
        } else {
            throw new IllegalArgumentException("Invalid side to move in FEN: " + fen);
        }

        castlingRights = 0;
        if (!"-".equals(parts[2])) {
            for (int i = 0; i < parts[2].length(); i++) {
                char c = parts[2].charAt(i);
                switch (c) {
                    case 'K':
                        castlingRights |= CASTLE_WHITE_KING;
                        break;
                    case 'Q':
                        castlingRights |= CASTLE_WHITE_QUEEN;
                        break;
                    case 'k':
                        castlingRights |= CASTLE_BLACK_KING;
                        break;
                    case 'q':
                        castlingRights |= CASTLE_BLACK_QUEEN;
                        break;
                    default:
                        throw new IllegalArgumentException("Invalid castling rights in FEN: " + fen);
                }
            }
        }

        enPassantSquare = "-".equals(parts[3]) ? -1 : Square.fromString(parts[3]);

        halfmoveClock = parts.length > 4 ? Integer.parseInt(parts[4]) : 0;
        fullmoveNumber = parts.length > 5 ? Integer.parseInt(parts[5]) : 1;

        whiteKingSquare = -1;
        blackKingSquare = -1;
        for (int square = 0; square < 64; square++) {
            int piece = squares[square];
            if (piece == Piece.KING) {
                whiteKingSquare = square;
            } else if (piece == -Piece.KING) {
                blackKingSquare = square;
            }
        }

        if (whiteKingSquare == -1 || blackKingSquare == -1) {
            throw new IllegalArgumentException("Invalid FEN: missing king(s): " + fen);
        }

        zobristKey = computeZobristKey();
    }

    public String toFen() {
        StringBuilder boardPart = new StringBuilder();
        for (int rank = 7; rank >= 0; rank--) {
            int empty = 0;
            for (int file = 0; file < 8; file++) {
                int square = Square.fromFileRank(file, rank);
                int piece = squares[square];
                if (piece == Piece.EMPTY) {
                    empty++;
                } else {
                    if (empty > 0) {
                        boardPart.append(empty);
                        empty = 0;
                    }
                    boardPart.append(Piece.toFenChar(piece));
                }
            }
            if (empty > 0) {
                boardPart.append(empty);
            }
            if (rank > 0) {
                boardPart.append('/');
            }
        }

        StringBuilder castling = new StringBuilder();
        if ((castlingRights & CASTLE_WHITE_KING) != 0) {
            castling.append('K');
        }
        if ((castlingRights & CASTLE_WHITE_QUEEN) != 0) {
            castling.append('Q');
        }
        if ((castlingRights & CASTLE_BLACK_KING) != 0) {
            castling.append('k');
        }
        if ((castlingRights & CASTLE_BLACK_QUEEN) != 0) {
            castling.append('q');
        }

        return boardPart
            + " "
            + (sideToMove == 1 ? "w" : "b")
            + " "
            + (castling.length() == 0 ? "-" : castling.toString())
            + " "
            + (enPassantSquare == -1 ? "-" : Square.toString(enPassantSquare))
            + " "
            + halfmoveClock
            + " "
            + fullmoveNumber;
    }

    public List<Move> generateLegalMoves() {
        return generateLegalMoves(false);
    }

    public List<Move> generateLegalMoves(boolean capturesOnly) {
        List<Move> pseudoMoves = new ArrayList<>(64);
        generatePseudoMoves(pseudoMoves, capturesOnly);

        List<Move> legalMoves = new ArrayList<>(pseudoMoves.size());
        int us = sideToMove;
        for (Move move : pseudoMoves) {
            Undo undo = new Undo();
            makeMove(move, undo);
            int kingSquare = us == 1 ? whiteKingSquare : blackKingSquare;
            if (!isSquareAttacked(kingSquare, -us)) {
                legalMoves.add(move);
            }
            unmakeMove(move, undo);
        }
        return legalMoves;
    }

    public Move findLegalMove(String uciMove) {
        for (Move move : generateLegalMoves(false)) {
            if (move.toUci().equals(uciMove)) {
                return move;
            }
        }
        return null;
    }

    private void generatePseudoMoves(List<Move> moves, boolean capturesOnly) {
        int us = sideToMove;

        for (int from = 0; from < 64; from++) {
            int piece = squares[from];
            if (piece == Piece.EMPTY || Piece.colorOf(piece) != us) {
                continue;
            }

            int type = Piece.typeOf(piece);
            switch (type) {
                case Piece.PAWN:
                    generatePawnMoves(from, moves, capturesOnly);
                    break;
                case Piece.KNIGHT:
                    generateKnightMoves(from, moves, capturesOnly);
                    break;
                case Piece.BISHOP:
                    generateSlidingMoves(from, BISHOP_DIRECTIONS, moves, capturesOnly);
                    break;
                case Piece.ROOK:
                    generateSlidingMoves(from, ROOK_DIRECTIONS, moves, capturesOnly);
                    break;
                case Piece.QUEEN:
                    generateSlidingMoves(from, BISHOP_DIRECTIONS, moves, capturesOnly);
                    generateSlidingMoves(from, ROOK_DIRECTIONS, moves, capturesOnly);
                    break;
                case Piece.KING:
                    generateKingMoves(from, moves, capturesOnly);
                    break;
                default:
                    break;
            }
        }
    }

    private void generatePawnMoves(int from, List<Move> moves, boolean capturesOnly) {
        int us = sideToMove;
        int fromFile = Square.fileOf(from);
        int fromRank = Square.rankOf(from);

        int step = us == 1 ? 1 : -1;
        int promotionSourceRank = us == 1 ? 6 : 1;
        int startRank = us == 1 ? 1 : 6;

        int oneForwardRank = fromRank + step;
        if (Square.isOnBoard(fromFile, oneForwardRank)) {
            int oneForward = Square.fromFileRank(fromFile, oneForwardRank);

            if (fromRank == promotionSourceRank && squares[oneForward] == Piece.EMPTY) {
                addPromotions(moves, from, oneForward, false);
            } else if (!capturesOnly && squares[oneForward] == Piece.EMPTY) {
                moves.add(new Move(from, oneForward, 0, 0));
                if (fromRank == startRank) {
                    int twoForwardRank = fromRank + 2 * step;
                    int twoForward = Square.fromFileRank(fromFile, twoForwardRank);
                    if (squares[twoForward] == Piece.EMPTY) {
                        moves.add(new Move(from, twoForward, 0, Move.FLAG_PAWN_DOUBLE));
                    }
                }
            }
        }

        for (int df : new int[] {-1, 1}) {
            int toFile = fromFile + df;
            int toRank = fromRank + step;
            if (!Square.isOnBoard(toFile, toRank)) {
                continue;
            }
            int to = Square.fromFileRank(toFile, toRank);
            int target = squares[to];

            if (target != Piece.EMPTY && Piece.colorOf(target) == -us) {
                if (fromRank == promotionSourceRank) {
                    addPromotions(moves, from, to, true);
                } else {
                    moves.add(new Move(from, to, 0, Move.FLAG_CAPTURE));
                }
            }

            if (to == enPassantSquare) {
                moves.add(new Move(from, to, 0, Move.FLAG_CAPTURE | Move.FLAG_EN_PASSANT));
            }
        }
    }

    private void addPromotions(List<Move> moves, int from, int to, boolean capture) {
        int flags = Move.FLAG_PROMOTION | (capture ? Move.FLAG_CAPTURE : 0);
        moves.add(new Move(from, to, Piece.QUEEN, flags));
        moves.add(new Move(from, to, Piece.ROOK, flags));
        moves.add(new Move(from, to, Piece.BISHOP, flags));
        moves.add(new Move(from, to, Piece.KNIGHT, flags));
    }

    private void generateKnightMoves(int from, List<Move> moves, boolean capturesOnly) {
        int us = sideToMove;
        int fromFile = Square.fileOf(from);
        int fromRank = Square.rankOf(from);

        for (int[] jump : KNIGHT_JUMPS) {
            int toFile = fromFile + jump[0];
            int toRank = fromRank + jump[1];
            if (!Square.isOnBoard(toFile, toRank)) {
                continue;
            }
            int to = Square.fromFileRank(toFile, toRank);
            int target = squares[to];
            if (target == Piece.EMPTY) {
                if (!capturesOnly) {
                    moves.add(new Move(from, to, 0, 0));
                }
            } else if (Piece.colorOf(target) == -us) {
                moves.add(new Move(from, to, 0, Move.FLAG_CAPTURE));
            }
        }
    }

    private void generateSlidingMoves(int from, int[][] directions, List<Move> moves, boolean capturesOnly) {
        int us = sideToMove;
        int fromFile = Square.fileOf(from);
        int fromRank = Square.rankOf(from);

        for (int[] dir : directions) {
            int toFile = fromFile + dir[0];
            int toRank = fromRank + dir[1];
            while (Square.isOnBoard(toFile, toRank)) {
                int to = Square.fromFileRank(toFile, toRank);
                int target = squares[to];
                if (target == Piece.EMPTY) {
                    if (!capturesOnly) {
                        moves.add(new Move(from, to, 0, 0));
                    }
                } else {
                    if (Piece.colorOf(target) == -us) {
                        moves.add(new Move(from, to, 0, Move.FLAG_CAPTURE));
                    }
                    break;
                }
                toFile += dir[0];
                toRank += dir[1];
            }
        }
    }

    private void generateKingMoves(int from, List<Move> moves, boolean capturesOnly) {
        int us = sideToMove;
        int fromFile = Square.fileOf(from);
        int fromRank = Square.rankOf(from);

        for (int[] step : KING_STEPS) {
            int toFile = fromFile + step[0];
            int toRank = fromRank + step[1];
            if (!Square.isOnBoard(toFile, toRank)) {
                continue;
            }
            int to = Square.fromFileRank(toFile, toRank);
            int target = squares[to];
            if (target == Piece.EMPTY) {
                if (!capturesOnly) {
                    moves.add(new Move(from, to, 0, 0));
                }
            } else if (Piece.colorOf(target) == -us) {
                moves.add(new Move(from, to, 0, Move.FLAG_CAPTURE));
            }
        }

        if (capturesOnly) {
            return;
        }

        if (us == 1 && from == Square.E1) {
            if ((castlingRights & CASTLE_WHITE_KING) != 0
                && squares[Square.H1] == Piece.ROOK
                && squares[Square.F1] == Piece.EMPTY
                && squares[Square.G1] == Piece.EMPTY
                && !isSquareAttacked(Square.E1, -1)
                && !isSquareAttacked(Square.F1, -1)
                && !isSquareAttacked(Square.G1, -1)) {
                moves.add(new Move(Square.E1, Square.G1, 0, Move.FLAG_CASTLE));
            }
            if ((castlingRights & CASTLE_WHITE_QUEEN) != 0
                && squares[Square.A1] == Piece.ROOK
                && squares[Square.D1] == Piece.EMPTY
                && squares[Square.C1] == Piece.EMPTY
                && squares[Square.B1] == Piece.EMPTY
                && !isSquareAttacked(Square.E1, -1)
                && !isSquareAttacked(Square.D1, -1)
                && !isSquareAttacked(Square.C1, -1)) {
                moves.add(new Move(Square.E1, Square.C1, 0, Move.FLAG_CASTLE));
            }
        } else if (us == -1 && from == Square.E8) {
            if ((castlingRights & CASTLE_BLACK_KING) != 0
                && squares[Square.H8] == -Piece.ROOK
                && squares[Square.F8] == Piece.EMPTY
                && squares[Square.G8] == Piece.EMPTY
                && !isSquareAttacked(Square.E8, 1)
                && !isSquareAttacked(Square.F8, 1)
                && !isSquareAttacked(Square.G8, 1)) {
                moves.add(new Move(Square.E8, Square.G8, 0, Move.FLAG_CASTLE));
            }
            if ((castlingRights & CASTLE_BLACK_QUEEN) != 0
                && squares[Square.A8] == -Piece.ROOK
                && squares[Square.D8] == Piece.EMPTY
                && squares[Square.C8] == Piece.EMPTY
                && squares[Square.B8] == Piece.EMPTY
                && !isSquareAttacked(Square.E8, 1)
                && !isSquareAttacked(Square.D8, 1)
                && !isSquareAttacked(Square.C8, 1)) {
                moves.add(new Move(Square.E8, Square.C8, 0, Move.FLAG_CASTLE));
            }
        }
    }

    public boolean isInCheck(int side) {
        int kingSquare = side == 1 ? whiteKingSquare : blackKingSquare;
        return isSquareAttacked(kingSquare, -side);
    }

    public boolean isSquareAttacked(int square, int bySide) {
        int file = Square.fileOf(square);
        int rank = Square.rankOf(square);

        if (bySide == 1) {
            int r = rank - 1;
            if (r >= 0) {
                if (file - 1 >= 0 && squares[Square.fromFileRank(file - 1, r)] == Piece.PAWN) {
                    return true;
                }
                if (file + 1 < 8 && squares[Square.fromFileRank(file + 1, r)] == Piece.PAWN) {
                    return true;
                }
            }
        } else {
            int r = rank + 1;
            if (r < 8) {
                if (file - 1 >= 0 && squares[Square.fromFileRank(file - 1, r)] == -Piece.PAWN) {
                    return true;
                }
                if (file + 1 < 8 && squares[Square.fromFileRank(file + 1, r)] == -Piece.PAWN) {
                    return true;
                }
            }
        }

        int targetKnight = bySide == 1 ? Piece.KNIGHT : -Piece.KNIGHT;
        for (int[] jump : KNIGHT_JUMPS) {
            int f = file + jump[0];
            int r = rank + jump[1];
            if (Square.isOnBoard(f, r) && squares[Square.fromFileRank(f, r)] == targetKnight) {
                return true;
            }
        }

        int targetBishop = bySide == 1 ? Piece.BISHOP : -Piece.BISHOP;
        int targetRook = bySide == 1 ? Piece.ROOK : -Piece.ROOK;
        int targetQueen = bySide == 1 ? Piece.QUEEN : -Piece.QUEEN;

        for (int[] dir : BISHOP_DIRECTIONS) {
            int f = file + dir[0];
            int r = rank + dir[1];
            while (Square.isOnBoard(f, r)) {
                int piece = squares[Square.fromFileRank(f, r)];
                if (piece != Piece.EMPTY) {
                    if (piece == targetBishop || piece == targetQueen) {
                        return true;
                    }
                    break;
                }
                f += dir[0];
                r += dir[1];
            }
        }

        for (int[] dir : ROOK_DIRECTIONS) {
            int f = file + dir[0];
            int r = rank + dir[1];
            while (Square.isOnBoard(f, r)) {
                int piece = squares[Square.fromFileRank(f, r)];
                if (piece != Piece.EMPTY) {
                    if (piece == targetRook || piece == targetQueen) {
                        return true;
                    }
                    break;
                }
                f += dir[0];
                r += dir[1];
            }
        }

        int targetKing = bySide == 1 ? Piece.KING : -Piece.KING;
        for (int[] step : KING_STEPS) {
            int f = file + step[0];
            int r = rank + step[1];
            if (Square.isOnBoard(f, r) && squares[Square.fromFileRank(f, r)] == targetKing) {
                return true;
            }
        }

        return false;
    }

    public void makeMove(Move move, Undo undo) {
        int from = move.from;
        int to = move.to;

        int movingPiece = squares[from];
        int capturedPiece = squares[to];

        undo.movedPiece = movingPiece;
        undo.capturedPiece = capturedPiece;
        undo.castlingRights = castlingRights;
        undo.enPassantSquare = enPassantSquare;
        undo.halfmoveClock = halfmoveClock;
        undo.fullmoveNumber = fullmoveNumber;
        undo.whiteKingSquare = whiteKingSquare;
        undo.blackKingSquare = blackKingSquare;
        undo.zobristKey = zobristKey;

        zobristKey ^= zobristPieceKey(movingPiece, from);

        squares[from] = Piece.EMPTY;

        if (move.isEnPassant()) {
            int captureSquare = sideToMove == 1 ? to - 8 : to + 8;
            undo.capturedPiece = squares[captureSquare];
            zobristKey ^= zobristPieceKey(undo.capturedPiece, captureSquare);
            squares[captureSquare] = Piece.EMPTY;
        } else if (capturedPiece != Piece.EMPTY) {
            zobristKey ^= zobristPieceKey(capturedPiece, to);
        }

        int placedPiece = movingPiece;
        if (move.isPromotion()) {
            placedPiece = Piece.make(sideToMove, move.promotion);
        }
        squares[to] = placedPiece;
        zobristKey ^= zobristPieceKey(placedPiece, to);

        if (move.isCastle()) {
            if (to == Square.G1) {
                zobristKey ^= zobristPieceKey(Piece.ROOK, Square.H1);
                squares[Square.H1] = Piece.EMPTY;
                squares[Square.F1] = Piece.ROOK;
                zobristKey ^= zobristPieceKey(Piece.ROOK, Square.F1);
            } else if (to == Square.C1) {
                zobristKey ^= zobristPieceKey(Piece.ROOK, Square.A1);
                squares[Square.A1] = Piece.EMPTY;
                squares[Square.D1] = Piece.ROOK;
                zobristKey ^= zobristPieceKey(Piece.ROOK, Square.D1);
            } else if (to == Square.G8) {
                zobristKey ^= zobristPieceKey(-Piece.ROOK, Square.H8);
                squares[Square.H8] = Piece.EMPTY;
                squares[Square.F8] = -Piece.ROOK;
                zobristKey ^= zobristPieceKey(-Piece.ROOK, Square.F8);
            } else if (to == Square.C8) {
                zobristKey ^= zobristPieceKey(-Piece.ROOK, Square.A8);
                squares[Square.A8] = Piece.EMPTY;
                squares[Square.D8] = -Piece.ROOK;
                zobristKey ^= zobristPieceKey(-Piece.ROOK, Square.D8);
            }
        }

        zobristKey ^= ZOBRIST_CASTLING[castlingRights];
        if (enPassantSquare != -1) {
            zobristKey ^= ZOBRIST_EN_PASSANT_FILE[Square.fileOf(enPassantSquare)];
        }

        if (movingPiece == Piece.KING) {
            whiteKingSquare = to;
            castlingRights &= ~(CASTLE_WHITE_KING | CASTLE_WHITE_QUEEN);
        } else if (movingPiece == -Piece.KING) {
            blackKingSquare = to;
            castlingRights &= ~(CASTLE_BLACK_KING | CASTLE_BLACK_QUEEN);
        }

        if (Piece.typeOf(movingPiece) == Piece.ROOK) {
            clearRookCastlingByMove(from);
        }

        if (undo.capturedPiece != Piece.EMPTY && Piece.typeOf(undo.capturedPiece) == Piece.ROOK) {
            clearRookCastlingByCapture(to);
        }

        enPassantSquare = -1;
        if (move.isPawnDouble()) {
            enPassantSquare = sideToMove == 1 ? to - 8 : to + 8;
        }

        zobristKey ^= ZOBRIST_CASTLING[castlingRights];
        if (enPassantSquare != -1) {
            zobristKey ^= ZOBRIST_EN_PASSANT_FILE[Square.fileOf(enPassantSquare)];
        }

        if (Piece.typeOf(movingPiece) == Piece.PAWN || undo.capturedPiece != Piece.EMPTY) {
            halfmoveClock = 0;
        } else {
            halfmoveClock++;
        }

        if (sideToMove == -1) {
            fullmoveNumber++;
        }

        sideToMove = -sideToMove;
        zobristKey ^= ZOBRIST_SIDE;
    }

    public void unmakeMove(Move move, Undo undo) {
        sideToMove = -sideToMove;

        int from = move.from;
        int to = move.to;

        squares[from] = undo.movedPiece;

        if (move.isEnPassant()) {
            squares[to] = Piece.EMPTY;
            int captureSquare = sideToMove == 1 ? to - 8 : to + 8;
            squares[captureSquare] = undo.capturedPiece;
        } else {
            squares[to] = undo.capturedPiece;
        }

        if (move.isCastle()) {
            if (to == Square.G1) {
                squares[Square.H1] = Piece.ROOK;
                squares[Square.F1] = Piece.EMPTY;
            } else if (to == Square.C1) {
                squares[Square.A1] = Piece.ROOK;
                squares[Square.D1] = Piece.EMPTY;
            } else if (to == Square.G8) {
                squares[Square.H8] = -Piece.ROOK;
                squares[Square.F8] = Piece.EMPTY;
            } else if (to == Square.C8) {
                squares[Square.A8] = -Piece.ROOK;
                squares[Square.D8] = Piece.EMPTY;
            }
        }

        castlingRights = undo.castlingRights;
        enPassantSquare = undo.enPassantSquare;
        halfmoveClock = undo.halfmoveClock;
        fullmoveNumber = undo.fullmoveNumber;
        whiteKingSquare = undo.whiteKingSquare;
        blackKingSquare = undo.blackKingSquare;
        zobristKey = undo.zobristKey;
    }

    private void clearRookCastlingByMove(int fromSquare) {
        switch (fromSquare) {
            case Square.H1:
                castlingRights &= ~CASTLE_WHITE_KING;
                break;
            case Square.A1:
                castlingRights &= ~CASTLE_WHITE_QUEEN;
                break;
            case Square.H8:
                castlingRights &= ~CASTLE_BLACK_KING;
                break;
            case Square.A8:
                castlingRights &= ~CASTLE_BLACK_QUEEN;
                break;
            default:
                break;
        }
    }

    private void clearRookCastlingByCapture(int toSquare) {
        switch (toSquare) {
            case Square.H1:
                castlingRights &= ~CASTLE_WHITE_KING;
                break;
            case Square.A1:
                castlingRights &= ~CASTLE_WHITE_QUEEN;
                break;
            case Square.H8:
                castlingRights &= ~CASTLE_BLACK_KING;
                break;
            case Square.A8:
                castlingRights &= ~CASTLE_BLACK_QUEEN;
                break;
            default:
                break;
        }
    }

    private long computeZobristKey() {
        long key = 0L;

        for (int square = 0; square < 64; square++) {
            int piece = squares[square];
            if (piece != Piece.EMPTY) {
                key ^= zobristPieceKey(piece, square);
            }
        }

        key ^= ZOBRIST_CASTLING[castlingRights];
        if (enPassantSquare != -1) {
            key ^= ZOBRIST_EN_PASSANT_FILE[Square.fileOf(enPassantSquare)];
        }
        if (sideToMove == -1) {
            key ^= ZOBRIST_SIDE;
        }

        return key;
    }

    private static long zobristPieceKey(int piece, int square) {
        int pieceIndex = zobristPieceIndex(piece);
        return ZOBRIST_PIECE[pieceIndex][square];
    }

    private static int zobristPieceIndex(int piece) {
        int type = Piece.typeOf(piece) - 1;
        return piece > 0 ? type : 6 + type;
    }
}
