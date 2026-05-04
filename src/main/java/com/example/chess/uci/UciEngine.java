package com.example.chess.uci;

import com.example.chess.engine.Board;
import com.example.chess.engine.Move;
import com.example.chess.engine.Perft;
import com.example.chess.engine.Search;
import com.example.chess.engine.SearchLimits;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Locale;

public final class UciEngine {
    private static final String ENGINE_NAME = "JavaBaselineEngine";
    private static final String ENGINE_AUTHOR = "Codex + User";

    private final Object searchGuard = new Object();

    private Board board;
    private Search activeSearch;
    private Thread searchThread;

    public UciEngine() {
        this.board = new Board();
    }

    public void loop() throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                if (!handleCommand(line)) {
                    break;
                }
            }
        } finally {
            stopSearch();
        }
    }

    private boolean handleCommand(String line) {
        String[] tokens = line.split("\\s+");
        String command = tokens[0].toLowerCase(Locale.ROOT);
        if ("uci".equals(command)) {
            System.out.println("id name " + ENGINE_NAME);
            System.out.println("id author " + ENGINE_AUTHOR);
            System.out.println("uciok");
            return true;
        }
        if ("isready".equals(command)) {
            System.out.println("readyok");
            return true;
        }
        if ("ucinewgame".equals(command)) {
            stopSearch();
            board.resetToStartPosition();
            return true;
        }
        if ("position".equals(command)) {
            stopSearch();
            applyPosition(line);
            return true;
        }
        if ("go".equals(command)) {
            startSearch(parseGo(tokens));
            return true;
        }
        if ("stop".equals(command)) {
            stopSearch();
            return true;
        }
        if ("quit".equals(command)) {
            stopSearch();
            return false;
        }
        if ("perft".equals(command)) {
            int depth = tokens.length > 1 ? Integer.parseInt(tokens[1]) : 4;
            long nodes = Perft.perft(board.copy(), depth);
            System.out.println("info string perft depth=" + depth + " nodes=" + nodes);
            return true;
        }
        if ("d".equals(command)) {
            System.out.println("info string fen " + board.toFen());
            return true;
        }
        return true;
    }

    private void startSearch(SearchLimits limits) {
        stopSearch();

        Board searchBoard = board.copy();
        Search search = new Search(searchBoard, limits);

        Thread thread = new Thread(() -> {
            Search.Result result = search.search();
            System.out.println("bestmove " + result.bestMoveUci());
            synchronized (searchGuard) {
                if (activeSearch == search) {
                    activeSearch = null;
                    searchThread = null;
                }
            }
        }, "uci-search");

        synchronized (searchGuard) {
            activeSearch = search;
            searchThread = thread;
        }

        thread.start();
    }

    private void stopSearch() {
        Search searchToStop;
        Thread threadToJoin;

        synchronized (searchGuard) {
            searchToStop = activeSearch;
            threadToJoin = searchThread;
            activeSearch = null;
            searchThread = null;
        }

        if (searchToStop != null) {
            searchToStop.stop();
        }

        if (threadToJoin != null) {
            try {
                threadToJoin.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private SearchLimits parseGo(String[] tokens) {
        int depth = -1;
        long moveTime = -1;

        long wtime = -1;
        long btime = -1;
        long winc = 0;
        long binc = 0;
        int movesToGo = -1;
        boolean infinite = false;

        for (int i = 1; i < tokens.length; i++) {
            String token = tokens[i];
            switch (token) {
                case "depth":
                    if (i + 1 < tokens.length) {
                        depth = Integer.parseInt(tokens[++i]);
                    }
                    break;
                case "movetime":
                    if (i + 1 < tokens.length) {
                        moveTime = Long.parseLong(tokens[++i]);
                    }
                    break;
                case "wtime":
                    if (i + 1 < tokens.length) {
                        wtime = Long.parseLong(tokens[++i]);
                    }
                    break;
                case "btime":
                    if (i + 1 < tokens.length) {
                        btime = Long.parseLong(tokens[++i]);
                    }
                    break;
                case "winc":
                    if (i + 1 < tokens.length) {
                        winc = Long.parseLong(tokens[++i]);
                    }
                    break;
                case "binc":
                    if (i + 1 < tokens.length) {
                        binc = Long.parseLong(tokens[++i]);
                    }
                    break;
                case "movestogo":
                    if (i + 1 < tokens.length) {
                        movesToGo = Integer.parseInt(tokens[++i]);
                    }
                    break;
                case "infinite":
                    infinite = true;
                    break;
                default:
                    break;
            }
        }

        if (depth <= 0) {
            depth = 64;
        }

        if (moveTime <= 0 && !infinite && (wtime > 0 || btime > 0)) {
            long remaining = board.sideToMove() == 1 ? wtime : btime;
            long increment = board.sideToMove() == 1 ? winc : binc;
            int mtg = movesToGo > 0 ? movesToGo : 30;

            long target = remaining / Math.max(12, mtg) + increment / 2;
            long safeCap = Math.max(1, remaining - 5);
            moveTime = Math.max(1, Math.min(target, safeCap));
        }

        if (moveTime <= 0 && !infinite && depth >= 64) {
            moveTime = 1_000;
        }

        return new SearchLimits(depth, moveTime);
    }

    private void applyPosition(String line) {
        String[] tokens = line.split("\\s+");
        if (tokens.length < 2) {
            return;
        }

        int index = 1;

        if ("startpos".equals(tokens[index])) {
            board.resetToStartPosition();
            index++;
        } else if ("fen".equals(tokens[index])) {
            index++;
            StringBuilder fen = new StringBuilder();
            while (index < tokens.length && !"moves".equals(tokens[index])) {
                if (fen.length() > 0) {
                    fen.append(' ');
                }
                fen.append(tokens[index]);
                index++;
            }
            board.setFromFen(fen.toString());
        }

        if (index < tokens.length && "moves".equals(tokens[index])) {
            index++;
            while (index < tokens.length) {
                String moveString = tokens[index++];
                Move move = board.findLegalMove(moveString);
                if (move == null) {
                    System.out.println("info string illegal move ignored: " + moveString);
                    break;
                }
                board.makeMove(move, new com.example.chess.engine.Undo());
            }
        }
    }
}
