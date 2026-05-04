package com.example.chess;

import com.example.chess.uci.UciEngine;

public final class UciMain {
    private UciMain() {
    }

    public static void main(String[] args) throws Exception {
        new UciEngine().loop();
    }
}
