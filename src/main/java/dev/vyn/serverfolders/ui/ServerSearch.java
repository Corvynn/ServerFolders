package dev.vyn.serverfolders.ui;

import net.minecraft.client.multiplayer.ServerData;

import java.util.Locale;

public final class ServerSearch {
    private static String query = "";

    private ServerSearch() {}

    public static String query() {
        return query;
    }

    public static void setQuery(String value) {
        query = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean matches(ServerData server) {
        return query.isEmpty()
                || server.name != null && server.name.toLowerCase(Locale.ROOT).contains(query)
                || server.ip != null && server.ip.toLowerCase(Locale.ROOT).contains(query);
    }
}
