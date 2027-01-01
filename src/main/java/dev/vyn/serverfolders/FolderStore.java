package dev.vyn.serverfolders;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ServerData;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class FolderStore {
    public static final String PINNED_ID = "pinned";
    public static final String OTHER_ID = "other";
    public static final int MAX_NAME = 32;

    //i hope top god this works
    //1=og for
    //2= stable UUID, "name" map 4 remathc uing 
    public static final int CONFIG_VERSION = 2;

    public record Option(String key, String label, boolean def) {}

    public static final String OPT_MOTD = "motd";
    public static final String OPT_ICONS = "icons";
    public static final String OPT_PING = "ping";
    public static final String OPT_PLAYERS = "players";
    public static final String OPT_ADDRESS = "address";
    public static final String OPT_COMPACT = "compact";
    public static final String OPT_COUNTS = "counts";
    public static final String OPT_LOCK = "lock";
    public static final String OPT_SNAP = "snap";

    public static final List<Option> OPTIONS = List.of(
            new Option(OPT_MOTD, "Description (MOTD)", true),
            new Option(OPT_ICONS, "Server icons", true),
            new Option(OPT_PING, "Ping bars + ms", true),
            new Option(OPT_PLAYERS, "Player count", true),
            new Option(OPT_ADDRESS, "Server address", false),
            new Option(OPT_COMPACT, "Compact rows", false),
            new Option(OPT_COUNTS, "Folder counts", true),
            new Option(OPT_LOCK, "Lock panels", false),
            new Option(OPT_SNAP, "Snap to grid", false)
    );

    public static final int[] PALETTE = {
            0xFF5B8CFF, // blue
            0xFFFF6B9D, // pink
            0xFF3DDC97, // mint
            0xFFFFB84D, // amber
            0xFFB57BFF, // purple
            0xFF4DD0E1, // cyan
            0xFFFF7A59, // coral
            0xFFA3E635  // lime - add more if you want to
    };

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static FolderStore instance;

    // organisin "ip|name"
    private static volatile Set<String> duplicateIps = Set.of();

    public static final class Folder {
        // stable identity
        public String id;
        public String name;
        public int color;
        public List<String> servers = new ArrayList<>();

        public Folder() {}

        public Folder(String name) {
            this.id = UUID.randomUUID().toString();
            this.name = name;
        }
    }

    private static final class Data {
        Integer version;
        List<Folder> folders = new ArrayList<>();
        List<String> pinned = new ArrayList<>();
        List<String> collapsed = new ArrayList<>();
        Boolean customUi;
        Map<String, int[]> panels = new LinkedHashMap<>();
        Map<String, int[]> sizes = new LinkedHashMap<>();
        Map<String, Boolean> options = new LinkedHashMap<>();
        // used to redong server whos' ip = editited
        Map<String, String> names = new LinkedHashMap<>();
    }

    private static Data fresh() {
        Data d = new Data();
        d.version = CONFIG_VERSION;
        return d;
    }

    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("server_folders.json");
    private Data data = fresh();
    private Integer lastSignature;

    private FolderStore() {}

    public static synchronized FolderStore get() {
        if (instance == null) {
            instance = new FolderStore();
            instance.load();
        }
        return instance;
    }

    //keys

    public static String key(ServerData server) {
        String ip = key(server.ip);
        if (duplicateIps.contains(ip)) {
            String name = server.name == null ? "" : server.name.trim().toLowerCase(Locale.ROOT);
            return ip + "|" + name;
        }
        return ip;
    }

    public static String key(String ip) {
        return ip == null ? "" : ip.trim().toLowerCase(Locale.ROOT);
    }

    public static String folderId(Folder folder) {
        return "f:" + (folder.id != null ? folder.id : folder.name);
    }

    //load / save

    private void load() {
        if (!Files.exists(file)) {
            data = fresh();
            return;
        }

        Data loaded = null;
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            loaded = GSON.fromJson(json, Data.class);
        } catch (Exception e) {
            LOGGER.error("[ServerFolders] Could not read {}, backing it up and starting fresh", file, e);
            backup("server_folders.json.bak");
        }

        if (loaded == null) {
            data = fresh();
            return;
        }
        data = loaded;

        if (data.folders == null) data.folders = new ArrayList<>();
        if (data.pinned == null) data.pinned = new ArrayList<>();
        if (data.collapsed == null) data.collapsed = new ArrayList<>();
        if (data.panels == null) data.panels = new LinkedHashMap<>();
        if (data.sizes == null) data.sizes = new LinkedHashMap<>();
        if (data.options == null) data.options = new LinkedHashMap<>();
        if (data.names == null) data.names = new LinkedHashMap<>();
        data.folders.removeIf(f -> f == null || f.name == null);
        for (Folder f : data.folders) {
            if (f.servers == null) f.servers = new ArrayList<>();
        }

        boolean needsSave = false;
        int loadedVersion = data.version == null ? 0 : data.version;

        if (loadedVersion < CONFIG_VERSION) {
            //bakup old config
            backup("server_folders.json.v" + loadedVersion + ".bak");
            LOGGER.info("[ServerFolders] Upgrading config from version {} to {}", loadedVersion, CONFIG_VERSION);
            data.version = CONFIG_VERSION;
            needsSave = true;
        } else if (loadedVersion > CONFIG_VERSION) {
            LOGGER.warn("[ServerFolders] Config was written by a newer version ({}), some settings may be ignored",
                    loadedVersion);
        }

        // v1 -> v2
        // also repairs hand-edited files with missing / duplicate ids.
        if (ensureFolderIds()) needsSave = true;

        if (needsSave) save();
    }

    private void backup(String fileName) {
        try {
            Files.copy(file, file.resolveSibling(fileName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
        }
    }

    private boolean ensureFolderIds() {
        boolean changed = false;
        Set<String> seen = new HashSet<>();
        for (Folder f : data.folders) {
            if (f.id != null && !f.id.isBlank() && seen.add(f.id)) continue;
            String oldId = "f:" + f.name;
            f.id = UUID.randomUUID().toString();
            seen.add(f.id);
            String newId = folderId(f);
            moveKey(data.panels, oldId, newId);
            moveKey(data.sizes, oldId, newId);
            if (data.collapsed.remove(oldId)) data.collapsed.add(newId);
            changed = true;
        }
        return changed;
    }

    private static <V> void moveKey(Map<String, V> map, String from, String to) {
        V value = map.remove(from);
        if (value != null) map.put(to, value);
    }

    public synchronized void save() {
        try {
            if (data.version == null || data.version < CONFIG_VERSION) data.version = CONFIG_VERSION;
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling("server_folders.json.tmp");
            Files.writeString(tmp, GSON.toJson(data), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOGGER.error("[ServerFolders] Could not save {}", file, e);
        }
    }

    /**
     * Call with the current saved server list (cheap to call every frame, it does nothing unless a server's
     * name or address changed). It:
     * 1. works out which addresses are shared by several servers, so key() can tell them apart,
     * 2. remembers the name of every server that is in a folder or pinned,
     * 3. if a pinned/foldered server's address was edited, finds the server again by its name and moves the
     * folder/pin over to the new address instead of silently dropping it.
     * Entries for servers that are really gone are left alone, so re-adding the server restores its folder.
     */
    public synchronized void reconcile(List<ServerData> servers) {
        int signature = 1;
        for (ServerData d : servers) signature = 31 * signature + Objects.hash(d.ip, d.name);
        if (lastSignature != null && lastSignature == signature) return;
        lastSignature = signature;

        boolean dirty = false;

        // 1. duplicate addresses
        Map<String, Integer> counts = new HashMap<>();
        for (ServerData d : servers) counts.merge(key(d.ip), 1, Integer::sum);
        Set<String> dups = new HashSet<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > 1) dups.add(e.getKey());
        }
        duplicateIps = Set.copyOf(dups);

        Set<String> assigned = assignedKeys();

        // An address that just became shared: move its plain key onto the first server using it.
        for (String ip : dups) {
            if (!assigned.contains(ip)) continue;
            for (ServerData d : servers) {
                if (key(d.ip).equals(ip)) {
                    String composite = key(d);
                    remapKey(ip, composite);
                    assigned.remove(ip);
                    assigned.add(composite);
                    dirty = true;
                    break;
                }
            }
        }

        // 2. remember names
        Map<String, ServerData> byKey = new HashMap<>();
        for (ServerData d : servers) byKey.putIfAbsent(key(d), d);
        for (String k : assigned) {
            ServerData d = byKey.get(k);
            if (d == null) continue;
            String name = nameOf(d);
            if (!name.equals(data.names.get(k))) {
                data.names.put(k, name);
                dirty = true;
            }
        }

        // 3. re-match edited servers
        for (String orphan : new ArrayList<>(assigned)) {
            if (byKey.containsKey(orphan)) continue;
            String remembered = data.names.get(orphan);
            if (remembered == null || remembered.isBlank()) continue;

            ServerData match = null;
            int matches = 0;
            for (ServerData d : servers) {
                if (assigned.contains(key(d))) continue;
                if (remembered.equalsIgnoreCase(nameOf(d))) {
                    match = d;
                    matches++;
                }
            }
            if (matches != 1) continue;

            String newKey = key(match);
            remapKey(orphan, newKey);
            assigned.remove(orphan);
            assigned.add(newKey);
            data.names.remove(orphan);
            data.names.put(newKey, nameOf(match));
            dirty = true;
        }

        if (data.names.keySet().removeIf(k -> !assigned.contains(k))) dirty = true;
        if (dirty) save();
    }

    private static String nameOf(ServerData d) {
        return d.name == null ? "" : d.name.trim();
    }

    private Set<String> assignedKeys() {
        Set<String> keys = new HashSet<>(data.pinned);
        for (Folder f : data.folders) keys.addAll(f.servers);
        return keys;
    }

    private void remapKey(String from, String to) {
        if (from.equals(to)) return;
        for (Folder f : data.folders) {
            int i = f.servers.indexOf(from);
            if (i < 0) continue;
            f.servers.remove(i);
            if (!f.servers.contains(to)) f.servers.add(i, to);
        }
        int i = data.pinned.indexOf(from);
        if (i >= 0) {
            data.pinned.remove(i);
            if (!data.pinned.contains(to)) data.pinned.add(i, to);
        }
    }

    // state

    public boolean isActive() {
        return !data.folders.isEmpty() || !data.pinned.isEmpty();
    }

    public boolean isCustomUi() {
        return data.customUi == null || data.customUi;
    }

    public void setCustomUi(boolean value) {
        data.customUi = value;
        save();
    }

    public List<Folder> folders() {
        return Collections.unmodifiableList(data.folders);
    }

    public boolean isPinned(String key) {
        return data.pinned.contains(key);
    }

    public Folder folderOf(String key) {
        for (Folder f : data.folders) {
            if (f.servers.contains(key)) return f;
        }
        return null;
    }

    public Folder findFolder(String name) {
        for (Folder f : data.folders) {
            if (f.name.equalsIgnoreCase(name)) return f;
        }
        return null;
    }

    public boolean isCollapsed(String id) {
        return data.collapsed.contains(id);
    }

    public int colorOf(Folder folder) {
        if (folder.color != 0) return folder.color;
        int index = Math.max(0, data.folders.indexOf(folder));
        return PALETTE[index % PALETTE.length];
    }

    public void cycleColor(Folder folder) {
        int current = colorOf(folder);
        int index = -1;
        for (int i = 0; i < PALETTE.length; i++) {
            if (PALETTE[i] == current) index = i;
        }
        folder.color = PALETTE[(index + 1) % PALETTE.length];
        save();
    }

    /** Sets a custom colour (RGB, alpha is forced to opaque). */
    public void setColor(Folder folder, int rgb) {
        folder.color = 0xFF000000 | (rgb & 0xFFFFFF);
        save();
    }

    /** Goes back to the automatic palette colour for this folder. */
    public void resetColor(Folder folder) {
        folder.color = 0;
        save();
    }

    public void togglePin(String key) {
        if (!data.pinned.remove(key)) data.pinned.add(key);
        save();
    }

    public void toggleCollapsed(String id) {
        if (!data.collapsed.remove(id)) data.collapsed.add(id);
        save();
    }

    public void moveToFolder(String key, Folder target) {
        placeServerBefore(key, target, null);
    }

    public void placeServerBefore(String key, Folder target, String beforeKey) {
        for (Folder f : data.folders) f.servers.remove(key);
        if (target != null && data.folders.contains(target)) {
            int pos = beforeKey == null ? target.servers.size() : target.servers.indexOf(beforeKey);
            if (pos < 0) pos = target.servers.size();
            target.servers.add(pos, key);
        }
        save();
    }

    public void moveFolderBefore(Folder folder, Folder before) {
        if (!data.folders.contains(folder) || folder == before) return;
        data.folders.remove(folder);
        int pos = before == null ? data.folders.size() : data.folders.indexOf(before);
        if (pos < 0) pos = data.folders.size();
        data.folders.add(pos, folder);
        save();
    }

    public void setPinned(String key, boolean pinned) {
        data.pinned.remove(key);
        if (pinned) data.pinned.add(key);
        save();
    }

    public int[] panelPos(String id) {
        int[] p = data.panels.get(id);
        return p != null && p.length >= 2 ? p : null;
    }

    public void setPanelPos(String id, int x, int y) {
        data.panels.put(id, new int[]{x, y});
        save();
    }

    public void resetLayout() {
        data.panels.clear();
        data.sizes.clear();
        save();
    }

    public boolean isOn(String key) {
        Boolean b = data.options.get(key);
        if (b != null) return b;
        for (Option o : OPTIONS) {
            if (o.key().equals(key)) return o.def();
        }
        return false;
    }

    public void setOn(String key, boolean value) {
        data.options.put(key, value);
        save();
    }

    public int[] panelSize(String id) {
        int[] s = data.sizes.get(id);
        return s != null && s.length >= 2 ? s : null;
    }

    public void setPanelSize(String id, int width, int bodyHeight) {
        data.sizes.put(id, new int[]{width, bodyHeight});
        save();
    }

    public void clearPanelSize(String id) {
        data.sizes.remove(id);
        save();
    }

    public String validateName(String raw, Folder ignore) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty()) return "Enter a folder name first.";
        if (name.length() > MAX_NAME) return "Folder names are limited to " + MAX_NAME + " characters.";
        Folder existing = findFolder(name);
        if (existing != null && existing != ignore) return "A folder called \"" + existing.name + "\" already exists.";
        return null;
    }

    public Folder createFolder(String raw) {
        if (validateName(raw, null) != null) return null;
        Folder f = new Folder(raw.trim());
        f.color = PALETTE[data.folders.size() % PALETTE.length];
        data.folders.add(f);
        save();
        return f;
    }

    // folders ided br uuid
    public boolean renameFolder(Folder folder, String raw) {
        if (validateName(raw, folder) != null) return false;
        folder.name = raw.trim();
        save();
        return true;
    }

    public void deleteFolder(Folder folder) {
        data.folders.remove(folder);
        data.collapsed.remove(folderId(folder));
        data.panels.remove(folderId(folder));
        data.sizes.remove(folderId(folder));
        save();
    }

    public void moveFolder(Folder folder, int delta) {
        int from = data.folders.indexOf(folder);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= data.folders.size()) return;
        Collections.swap(data.folders, from, to);
        save();
    }
}