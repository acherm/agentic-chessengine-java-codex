package com.example.chess.engine;

import java.util.List;

public final class Perft {
    private Perft() {
    }

    public static long perft(Board board, int depth) {
        if (depth == 0) {
            return 1;
        }

        List<Move> moves = board.generateLegalMoves(false);
        if (depth == 1) {
            return moves.size();
        }

        long nodes = 0;
        for (Move move : moves) {
            Undo undo = new Undo();
            board.makeMove(move, undo);
            nodes += perft(board, depth - 1);
            board.unmakeMove(move, undo);
        }
        return nodes;
    }

    public static long divide(Board board, int depth) {
        long total = 0;
        for (Move move : board.generateLegalMoves(false)) {
            Undo undo = new Undo();
            board.makeMove(move, undo);
            long child = perft(board, depth - 1);
            board.unmakeMove(move, undo);
            total += child;
            System.out.println(move.toUci() + ": " + child);
        }
        System.out.println("total: " + total);
        return total;
    }
}
