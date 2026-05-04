package com.example.chess;

import com.example.chess.engine.Board;
import com.example.chess.engine.Perft;

public final class PerftMain {
    private PerftMain() {
    }

    public static void main(String[] args) {
        Board board = new Board();
        int depth = 4;
        boolean divide = false;

        if (args.length > 0 && !args[0].isBlank()) {
            depth = Integer.parseInt(args[0]);
        }

        if (args.length > 1) {
            board.setFromFen(args[1]);
        }

        if (args.length > 2) {
            divide = "divide".equalsIgnoreCase(args[2]);
        }

        long start = System.currentTimeMillis();
        long nodes = divide ? Perft.divide(board, depth) : Perft.perft(board, depth);
        long elapsed = Math.max(1, System.currentTimeMillis() - start);
        System.out.println("depth=" + depth + " nodes=" + nodes + " timeMs=" + elapsed + " nps=" + (nodes * 1000L / elapsed));
    }
}
