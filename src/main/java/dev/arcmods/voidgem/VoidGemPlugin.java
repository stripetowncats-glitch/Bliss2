package dev.arcmods.voidgem;

import dev.xoperr.blissgems.api.BlissGemsAPI;
import dev.xoperr.blissgems.api.CooldownEntry;
import dev.xoperr.blissgems.api.GemDefinition;
import org.bukkit.Material;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * Void Gem addon for BlissGems.
 * Requires BlissGems 5.2.6+ and a Paper/Purpur 1.21+ server.
 */
public final class VoidGemPlugin extends JavaPlugin {
    private BlissGemsAPI bliss;
    private VoidGemAbilities abilities;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        RegisteredServiceProvider<BlissGemsAPI> registration =
                getServer().getServicesManager().getRegistration(BlissGemsAPI.class);
        if (registration == null) {
            getLogger().severe("BlissGems API was not found. Install/enable BlissGems first.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        bliss = registration.getProvider();
        GemDefinition voidGem = new GemDefinition.Builder("void")
                .displayName("Void Gem")
                .description("A Mythic gem forged from the darkness between worlds")
                .color("§8")
                .plugin(getName())
                .maxTier(2)
                .minTier(2)
                .material(Material.AMETHYST_SHARD)
                .t2CustomModelData(9901)
                .t2DisplayName("§8Void Gem")
                .t2Lore(List.of(
                        "§8MYTHIC",
                        "§7A gem forged in the endless void.",
                        "§8Abyssal Charge • Gravitational Rift",
                        "§8Event Horizon"
                ))
                .build();

        try {
            bliss.getGemRegistry().registerGem(voidGem);
        } catch (IllegalArgumentException alreadyRegistered) {
            getLogger().severe("A gem with ID 'void' is already registered. Disabling VoidGem to avoid a duplicate.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        abilities = new VoidGemAbilities(this, bliss);
        bliss.getGemRegistry().registerAbilities("void", abilities);
        bliss.getGemRegistry().registerPassives("void", abilities);
        bliss.getGemRegistry().registerCooldowns("void", List.of(
                new CooldownEntry("void-abyssal-charge", "Abyssal Charge"),
                new CooldownEntry("void-gravitational-rift", "Gravitational Rift"),
                new CooldownEntry("void-event-horizon", "Event Horizon")
        ));
        getServer().getPluginManager().registerEvents(abilities, this);

        getLogger().info("Void Gem Mythic registered. Give it with: /bliss give <player> void");
    }

    @Override
    public void onDisable() {
        if (abilities != null) {
            abilities.shutdown();
        }
    }
}
