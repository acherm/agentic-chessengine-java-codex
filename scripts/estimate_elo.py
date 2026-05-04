#!/usr/bin/env python3
import argparse
import math
import re
from dataclasses import dataclass


RESULT_RE = re.compile(r'^\[Result\s+"(1-0|0-1|1/2-1/2|\*)"\]$')
WHITE_RE = re.compile(r'^\[White\s+"(.+)"\]$')
BLACK_RE = re.compile(r'^\[Black\s+"(.+)"\]$')


@dataclass
class Counts:
    wins: int = 0
    draws: int = 0
    losses: int = 0

    @property
    def games(self) -> int:
        return self.wins + self.draws + self.losses

    @property
    def score(self) -> float:
        return self.wins + 0.5 * self.draws


def p_to_elo(p: float) -> float:
    p = min(max(p, 1e-6), 1 - 1e-6)
    return 400.0 * math.log10(p / (1.0 - p))


def normal_cdf(z: float) -> float:
    return 0.5 * (1.0 + math.erf(z / math.sqrt(2.0)))


def parse_pgn(path: str, engine_name: str) -> Counts:
    counts = Counts()

    white = None
    black = None
    result = None

    def flush_game() -> None:
        nonlocal white, black, result, counts
        if not white or not black or not result or result == "*":
            return

        if white == engine_name:
            engine_score = 1.0 if result == "1-0" else 0.5 if result == "1/2-1/2" else 0.0
        elif black == engine_name:
            engine_score = 1.0 if result == "0-1" else 0.5 if result == "1/2-1/2" else 0.0
        else:
            white = None
            black = None
            result = None
            return

        if engine_score == 1.0:
            counts.wins += 1
        elif engine_score == 0.5:
            counts.draws += 1
        else:
            counts.losses += 1

        white = None
        black = None
        result = None

    with open(path, "r", encoding="utf-8", errors="ignore") as f:
        for raw_line in f:
            line = raw_line.strip()

            m = WHITE_RE.match(line)
            if m:
                white = m.group(1)
                continue

            m = BLACK_RE.match(line)
            if m:
                black = m.group(1)
                continue

            m = RESULT_RE.match(line)
            if m:
                result = m.group(1)
                continue

            if line == "":
                flush_game()

    flush_game()

    return counts


def main() -> None:
    parser = argparse.ArgumentParser(description="Estimate Elo difference from a PGN match")
    parser.add_argument("pgn", help="PGN file path")
    parser.add_argument("--engine-name", default="JavaBaselineEngine", help="engine name as written in PGN tags")
    parser.add_argument(
        "--tsv",
        action="store_true",
        help="print one tab-separated line: games wins draws losses score_pct elo_diff ci_low ci_high los_pct",
    )
    args = parser.parse_args()

    counts = parse_pgn(args.pgn, args.engine_name)
    n = counts.games
    if n == 0:
        raise SystemExit("No finished games found for given engine name")

    samples = [1.0] * counts.wins + [0.5] * counts.draws + [0.0] * counts.losses
    mean_score = sum(samples) / n

    if n > 1:
        variance = sum((x - mean_score) ** 2 for x in samples) / (n - 1)
    else:
        variance = 0.25
    se = math.sqrt(variance / n)

    elo = p_to_elo(mean_score)
    p_low = min(max(mean_score - 1.96 * se, 1e-6), 1 - 1e-6)
    p_high = min(max(mean_score + 1.96 * se, 1e-6), 1 - 1e-6)
    elo_low = p_to_elo(p_low)
    elo_high = p_to_elo(p_high)

    if se > 0:
        los = normal_cdf((mean_score - 0.5) / se)
    else:
        los = 1.0 if mean_score > 0.5 else 0.0

    score_pct = 100.0 * mean_score
    los_pct = 100.0 * los

    if args.tsv:
        print(
            f"{n}\t{counts.wins}\t{counts.draws}\t{counts.losses}\t"
            f"{score_pct:.4f}\t{elo:.4f}\t{elo_low:.4f}\t{elo_high:.4f}\t{los_pct:.4f}"
        )
        return

    print(f"Games: {n}")
    print(f"W/D/L: {counts.wins}/{counts.draws}/{counts.losses}")
    print(f"Score: {counts.score:.1f}/{n} ({score_pct:.2f}%)")
    print(f"Estimated Elo difference (engine - opponent): {elo:+.1f}")
    print(f"Approx 95% CI: [{elo_low:+.1f}, {elo_high:+.1f}]")
    print(f"LOS (engine stronger than opponent): {los_pct:.1f}%")


if __name__ == "__main__":
    main()
