VOID GEM - BLISSGEMS MYTHIC ADDON
================================

WHAT THIS ZIP IS
----------------
This is the source project for a BlissGems addon. It is not a precompiled server JAR.
The server's BlissGems plugin is a separate dependency and is not bundled here.

TARGET
------
- Java Edition server
- Paper or Purpur 1.21+
- Java 21+
- BlissGems 5.2.6+

GEM
---
ID: void
Rarity: Mythic (Tier 2 only)
Base item: Amethyst Shard
Custom model data: 9901

ABILITIES
---------
1. Abyssal Charge (Mythic primary / main-hand left click)
   - First click starts charging; click again to fire.
   - 15-second charge time (300 ticks), matching Fire Gem's 300-tick default.
   - Fire-style 20-block action-bar meter and percentage readout, recolored black/gray.
   - Damage scales with charge. 100% charge = 16.8 HP = exactly 8.4 hearts.
   - Default cooldown: 35 seconds.

2. Gravitational Rift (Mythic secondary / main-hand right click)
   - 6-second protective field.
   - Reduces incoming damage to the gem holder by 50%.
   - Pushes nearby hostile entities away and deflects incoming projectiles.
   - Default cooldown: 30 seconds.

3. Event Horizon (third ability binding)
   - Creates a void vortex, pulls nearby hostile entities in, then bursts.
   - Default burst damage: 12 HP = 6 hearts.
   - Default cooldown: 60 seconds.
   - Whether this is reachable with the third ability key depends on the server's BlissGems keybind setup.

PASSIVES
--------
- Void Resistance: Resistance I.
- Abyssal Power: Speed I.
- Dark Hunger: the next normal hit against a target recently affected by a Void ability deals +20% damage.
- Void Walker is not included.

BUILDING THE SERVER JAR (WINDOWS)
---------------------------------
1. Install Java 21 or newer.
2. Install Apache Maven 3.9+ and add Maven to PATH.
3. Run build.bat.
4. The compiled plugin will appear at:
     target/VoidGem-Addon-1.0.0.jar
5. Copy that JAR into your server's plugins folder beside BlissGems.
6. Restart the server.

build.bat downloads the official BlissGems 5.2.6 jar into libs/ for compile-time API access.
If the download is blocked, manually copy your server's BlissGems 5.2.6 jar into that folder with this exact filename:
  BlissGems-5.2.6.jar

GIVING THE GEM
--------------
After both plugins load, use the BlissGems give command:
  /bliss give <player> void

RESOURCE PACK
-------------
Install VoidGem-ResourcePack.zip as an overlay ABOVE the normal BlissGems resource pack.
The separate resource pack ZIP is included alongside this source project.
The pack provides the Void Gem icon and the custom projectile orb model.

IMPORTANT NOTES
---------------
- This addon uses the documented BlissGems Addon API. It does not modify or replace BlissGems.
- The addon ZIP is source code; it must be built into a JAR before it can be placed in plugins/.
- Test abilities in a private/test world before enabling them on a public SMP.
- If the BlissGems API changes in a later release, rebuild against the matching API jar.
