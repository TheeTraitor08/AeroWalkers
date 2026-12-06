package aerowalker.linkage.client.ponder;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import net.createmod.ponder.api.registration.SharedTextRegistrationHelper;

final class ConvoyPonderText {
    private static final String PREFIX = "aerowalker.ponder.";
    private static final String SHARED = PREFIX + "shared.";
    private static final JsonObject ENGLISH = load();
    private ConvoyPonderText() {}
    private static JsonObject load() {
        try (InputStream in = ConvoyPonderText.class.getResourceAsStream("/assets/aerowalker/lang/en_us.json")) {
            if (in != null) {
                JsonElement root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                if (root.isJsonObject()) return root.getAsJsonObject();
            }
        } catch (IOException | RuntimeException ignored) {

        }
        return new JsonObject();
    }
    static String get(String key) {
        JsonElement value = ENGLISH.get(PREFIX + key);
        if (value != null && value.isJsonPrimitive()) return value.getAsString();
        if (key.equals("tag.walker_convoys")) return "Aerowalker Convoys";
        if (key.equals("tag.walker_convoys.description")) return "Connect walkers with physical chains.";
        return key.replace('_', ' ').replace('.', ' ');
    }
    static void register(SharedTextRegistrationHelper helper) {
        ENGLISH.entrySet().forEach(entry -> {
            if (entry.getKey().startsWith(SHARED) && entry.getValue().isJsonPrimitive())
                helper.registerSharedText(entry.getKey().substring(SHARED.length()), entry.getValue().getAsString());
        });
    }
}
