package com.example.rework.block;

import net.minecraft.util.StringRepresentable;

public enum VentMode implements StringRepresentable {
    /** Active: spreads Frost Crust and freezes nearby water. */
    CHILLING("chilling"),
    /** Idle: releases steam only. */
    DORMANT("dormant");

    private final String name;

    VentMode(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
