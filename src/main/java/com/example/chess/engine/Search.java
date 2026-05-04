package com.example.chess.engine;

import java.util.Comparator;
import java.util.List;

public final class Search {
    private static final int INF = 1_000_000;
    private static final int MATE_SCORE = 200_000;
    private static final int MAX_PLY = 128;
    private static final int MATE_TT_THRESHOLD = MATE_SCORE - 1_000;

    private final Board board;
    private final Evaluator evaluator;
    private final SearchLimits limits;
    private final TranspositionTable transpositionTable;

    private final Move[][] killerMoves;
    private final int[][][] historyHeuristic;
    private final long[] positionHistory;

    private volatile boolean stopRequested;

    private long hardStopNanos;
    private long nodes;

    public Search(Board board, SearchLimits limits) {
        this.board = board;
        this.limits = limits;
        this.evaluator = new Evaluator();
        this.transpositionTable = new TranspositionTable(32);
        this.killerMoves = new Move[MAX_PLY][2];
        this.historyHeuristic = new int[2][64][64];
        this.positionHistory = new long[MAX_PLY + 8];
        this.stopRequested = false;
    }

    public void stop() {
        stopRequested = true;
    }

    public Result search() {
        long startNanos = System.nanoTime();
        hardStopNanos = limits.maxTimeMillis > 0 ? startNanos + limits.maxTimeMillis * 1_000_000L : -1;

        positionHistory[0] = board.positionKey();

        List<Move> rootMoves = board.generateLegalMoves(false);
        if (rootMoves.isEmpty()) {
            return new Result(null, 0, 0, elapsedMillis(startNanos), 0);
        }

        Move bestMove = rootMoves.get(0);
        int bestScore = -INF;
        int depthReached = 0;

        int maxDepth = limits.maxDepth > 0 ? limits.maxDepth : 64;

        for (int depth = 1; depth <= maxDepth; depth++) {
            if (isStopped()) {
                break;
            }

            sortMoves(rootMoves, 0, bestMove, false);

            int alpha = -INF;
            int beta = INF;
            Move iterationBestMove = null;
            int iterationBestScore = -INF;

            for (Move move : rootMoves) {
                if (isStopped()) {
                    break;
                }

                Undo undo = new Undo();
                board.makeMove(move, undo);
                positionHistory[1] = board.positionKey();
                int score = -negamax(depth - 1, -beta, -alpha, 1);
                board.unmakeMove(move, undo);

                if (isStopped()) {
                    break;
                }

                if (score > iterationBestScore) {
                    iterationBestScore = score;
                    iterationBestMove = move;
                }

                if (score > alpha) {
                    alpha = score;
                }
            }

            if (iterationBestMove != null) {
                bestMove = iterationBestMove;
                bestScore = iterationBestScore;
                depthReached = depth;
                printInfo(depthReached, bestScore, bestMove, startNanos);
            }

            if (limits.maxTimeMillis > 0 && elapsedMillis(startNanos) >= limits.maxTimeMillis) {
                break;
            }
        }

        return new Result(bestMove, bestScore, nodes, elapsedMillis(startNanos), depthReached);
    }

    private int negamax(int depth, int alpha, int beta, int ply) {
        bumpNode();
        if (isStopped()) {
            return evaluator.evaluate(board);
        }

        if (ply >= MAX_PLY - 1) {
            return evaluator.evaluate(board);
        }

        if (board.halfmoveClock() >= 100 || isRepetition(ply)) {
            return 0;
        }

        boolean inCheck = board.isInCheck(board.sideToMove());
        if (depth <= 0) {
            return quiescence(alpha, beta, ply);
        }

        int alphaOrig = alpha;
        long key = board.positionKey();

        Move ttMove = null;
        int ttIndex = transpositionTable.index(key);
        if (transpositionTable.has(ttIndex, key)) {
            ttMove = transpositionTable.moveAt(ttIndex);
            int ttDepth = transpositionTable.depthAt(ttIndex);
            int ttScore = scoreFromTT(transpositionTable.scoreAt(ttIndex), ply);
            byte ttBound = transpositionTable.boundAt(ttIndex);

            if (ttDepth >= depth) {
                if (ttBound == TranspositionTable.BOUND_EXACT) {
                    return ttScore;
                }
                if (ttBound == TranspositionTable.BOUND_LOWER && ttScore >= beta) {
                    return ttScore;
                }
                if (ttBound == TranspositionTable.BOUND_UPPER && ttScore <= alpha) {
                    return ttScore;
                }
            }
        }

        List<Move> moves = board.generateLegalMoves(false);
        if (moves.isEmpty()) {
            if (inCheck) {
                return -MATE_SCORE + ply;
            }
            return 0;
        }

        sortMoves(moves, ply, ttMove, false);

        int sideIndex = board.sideToMove() == 1 ? 0 : 1;
        int bestScore = -INF;
        Move bestMove = null;
        int moveCount = 0;

        for (Move move : moves) {
            moveCount++;

            Undo undo = new Undo();
            board.makeMove(move, undo);
            positionHistory[ply + 1] = board.positionKey();

            int score;
            if (moveCount == 1) {
                score = -negamax(depth - 1, -beta, -alpha, ply + 1);
            } else {
                score = -negamax(depth - 1, -alpha - 1, -alpha, ply + 1);
                if (score > alpha && score < beta) {
                    score = -negamax(depth - 1, -beta, -alpha, ply + 1);
                }
            }

            board.unmakeMove(move, undo);

            if (isStopped()) {
                return alpha;
            }

            if (score > bestScore) {
                bestScore = score;
                bestMove = move;
            }

            if (score > alpha) {
                alpha = score;
            }

            if (alpha >= beta) {
                if (!isTactical(move)) {
                    addKiller(ply, move);
                    addHistory(sideIndex, move, depth);
                }
                break;
            }
        }

        if (bestMove == null) {
            bestMove = moves.get(0);
            bestScore = alpha;
        }

        byte bound = TranspositionTable.BOUND_EXACT;
        if (bestScore <= alphaOrig) {
            bound = TranspositionTable.BOUND_UPPER;
        } else if (bestScore >= beta) {
            bound = TranspositionTable.BOUND_LOWER;
        }

        transpositionTable.store(key, depth, scoreToTT(bestScore, ply), bound, bestMove);
        return bestScore;
    }

    private int quiescence(int alpha, int beta, int ply) {
        bumpNode();
        if (isStopped() || ply >= MAX_PLY - 1) {
            return evaluator.evaluate(board);
        }

        if (board.halfmoveClock() >= 100 || isRepetition(ply)) {
            return 0;
        }

        boolean inCheck = board.isInCheck(board.sideToMove());

        int standPat = evaluator.evaluate(board);
        if (!inCheck) {
            if (standPat >= beta) {
                return beta;
            }
            if (standPat > alpha) {
                alpha = standPat;
            }
        }

        List<Move> tacticalMoves = board.generateLegalMoves(inCheck ? false : true);
        if (tacticalMoves.isEmpty()) {
            if (inCheck) {
                return -MATE_SCORE + ply;
            }
            return inCheck ? -MATE_SCORE + ply : alpha;
        }

        sortMoves(tacticalMoves, ply, null, true);

        for (Move move : tacticalMoves) {
            if (!inCheck && !isTactical(move)) {
                continue;
            }

            Undo undo = new Undo();
            board.makeMove(move, undo);
            positionHistory[ply + 1] = board.positionKey();
            int score = -quiescence(-beta, -alpha, ply + 1);
            board.unmakeMove(move, undo);

            if (isStopped()) {
                return alpha;
            }

            if (score >= beta) {
                return beta;
            }
            if (score > alpha) {
                alpha = score;
            }
        }

        return alpha;
    }

    private boolean isRepetition(int ply) {
        long key = positionHistory[ply];
        int floor = ply - board.halfmoveClock();
        if (floor < 0) {
            floor = 0;
        }

        for (int i = ply - 2; i >= floor; i -= 2) {
            if (positionHistory[i] == key) {
                return true;
            }
        }

        return false;
    }

    private void sortMoves(List<Move> moves, int ply, Move ttMove, boolean quiescence) {
        final int sideIndex = board.sideToMove() == 1 ? 0 : 1;
        moves.sort(Comparator.comparingInt((Move move) -> -scoreMove(move, ply, ttMove, sideIndex, quiescence)));
    }

    private int scoreMove(Move move, int ply, Move ttMove, int sideIndex, boolean quiescence) {
        if (ttMove != null && sameMove(move, ttMove)) {
            return 2_000_000;
        }

        if (isTactical(move)) {
            int victimType = move.isEnPassant() ? Piece.PAWN : Piece.typeOf(board.pieceAt(move.to));
            int attackerType = Piece.typeOf(board.pieceAt(move.from));
            int score = 1_000_000 + 16 * Piece.materialValue(victimType) - Piece.materialValue(attackerType);
            if (move.isPromotion()) {
                score += Piece.materialValue(move.promotion);
            }
            return score;
        }

        if (quiescence) {
            return -1_000_000;
        }

        Move killerA = killerMoves[ply][0];
        if (killerA != null && sameMove(move, killerA)) {
            return 900_000;
        }
        Move killerB = killerMoves[ply][1];
        if (killerB != null && sameMove(move, killerB)) {
            return 800_000;
        }

        int history = historyHeuristic[sideIndex][move.from][move.to];
        if (move.isCastle()) {
            history += 50;
        }
        return history;
    }

    private static boolean isTactical(Move move) {
        return move.isCapture() || move.isPromotion();
    }

    private static boolean sameMove(Move a, Move b) {
        return a.from == b.from
            && a.to == b.to
            && a.promotion == b.promotion
            && a.flags == b.flags;
    }

    private void addKiller(int ply, Move move) {
        Move first = killerMoves[ply][0];
        if (first != null && sameMove(first, move)) {
            return;
        }
        killerMoves[ply][1] = first;
        killerMoves[ply][0] = move;
    }

    private void addHistory(int sideIndex, Move move, int depth) {
        int bonus = depth * depth;
        int current = historyHeuristic[sideIndex][move.from][move.to];
        int updated = current + bonus;
        if (updated > 200_000) {
            updated = 200_000;
        }
        historyHeuristic[sideIndex][move.from][move.to] = updated;
    }

    private int scoreToTT(int score, int ply) {
        if (score > MATE_TT_THRESHOLD) {
            return score + ply;
        }
        if (score < -MATE_TT_THRESHOLD) {
            return score - ply;
        }
        return score;
    }

    private int scoreFromTT(int score, int ply) {
        if (score > MATE_TT_THRESHOLD) {
            return score - ply;
        }
        if (score < -MATE_TT_THRESHOLD) {
            return score + ply;
        }
        return score;
    }

    private void bumpNode() {
        nodes++;
        if ((nodes & 1023) == 0 && hardStopNanos > 0 && System.nanoTime() >= hardStopNanos) {
            stopRequested = true;
        }
    }

    private boolean isStopped() {
        if (stopRequested) {
            return true;
        }
        if (hardStopNanos > 0 && System.nanoTime() >= hardStopNanos) {
            stopRequested = true;
            return true;
        }
        return false;
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private void printInfo(int depth, int score, Move bestMove, long startNanos) {
        long elapsed = Math.max(1L, elapsedMillis(startNanos));
        long nps = (nodes * 1000L) / elapsed;

        if (Math.abs(score) > MATE_SCORE - 1_000) {
            int mateDistance = (MATE_SCORE - Math.abs(score) + 1) / 2;
            int mate = score >= 0 ? mateDistance : -mateDistance;
            System.out.println("info depth " + depth
                + " score mate " + mate
                + " nodes " + nodes
                + " nps " + nps
                + " time " + elapsed
                + " pv " + bestMove.toUci());
        } else {
            System.out.println("info depth " + depth
                + " score cp " + score
                + " nodes " + nodes
                + " nps " + nps
                + " time " + elapsed
                + " pv " + bestMove.toUci());
        }
    }

    public static final class Result {
        public final Move bestMove;
        public final int score;
        public final long nodes;
        public final long elapsedMillis;
        public final int depth;

        public Result(Move bestMove, int score, long nodes, long elapsedMillis, int depth) {
            this.bestMove = bestMove;
            this.score = score;
            this.nodes = nodes;
            this.elapsedMillis = elapsedMillis;
            this.depth = depth;
        }

        public String bestMoveUci() {
            return bestMove == null ? "0000" : bestMove.toUci();
        }
    }
}
