package dev.nyan;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.LinkedHashMap;

/** Perfis salvos em config/nyanclient.json. */
public class Config {
    public static class Profile {
        public boolean bot, smBot, sounds = true, english, blur = true;   // bot = CPvP Bot; smBot = Spear Mace Bot (independentes)
        public int tier = 3, size = 1, opacity = 65; // Skill Tier: 1 (HT1, melhor) .. 5 (HT5, pior)

        public LinkedHashMap<String, Integer> values = new LinkedHashMap<>();

        Profile copy() { return GSON.fromJson(GSON.toJson(this), Profile.class); }
    }

    public String active = "Perfil 1";
    public LinkedHashMap<String, Profile> profiles = new LinkedHashMap<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nyanclient.json");
    public static Config data = new Config();

    public static Profile get() { return data.profiles.get(data.active); }

    public static void load() {
        try {
            if (Files.exists(FILE)) data = GSON.fromJson(Files.readString(FILE), Config.class);
        } catch (Exception e) {
            System.err.println("[Nyan] config inválida: " + e.getMessage());
            try { Files.copy(FILE, FILE.resolveSibling("nyanclient.json.bak"), StandardCopyOption.REPLACE_EXISTING); }
            catch (Exception ignored) {}
        }
        if (data == null || data.profiles == null) data = new Config();
        data.profiles.values().removeIf(p -> p == null);
        data.profiles.values().forEach(p -> {
            if (p.values == null) p.values = new LinkedHashMap<>();
            if (p.tier < 1 || p.tier > 5) p.tier = 3;   // perfis antigos (0 = nenhum) viram HT3 (equilibrado)
        });
        if (data.profiles.isEmpty()) data.profiles.put("Perfil 1", new Profile());
        if (!data.profiles.containsKey(data.active)) data.active = data.profiles.keySet().iterator().next();
    }

    public static void save() {
        try { Files.writeString(FILE, GSON.toJson(data)); }
        catch (Exception e) { System.err.println("[Nyan] falha ao salvar: " + e.getMessage()); }
    }

    public static void reset() { data.profiles.put(data.active, new Profile()); }

    public static void addProfile() {
        if (data.profiles.size() >= 6) return;
        int n = 1;
        while (data.profiles.containsKey("Perfil " + n)) n++;
        data.profiles.put("Perfil " + n, get().copy());
        data.active = "Perfil " + n;
    }

    public static void removeActive() {
        if (data.profiles.size() < 2) return;
        data.profiles.remove(data.active);
        data.active = data.profiles.keySet().iterator().next();
    }
}
