Offline test setup used while building Settings Hub. Not part of the mod.

stubs/    stand-in Minecraft/Fabric classes, so the mod's code compiles without Minecraft
harness/  fake versions of each Skyblock mod's config classes plus test programs
          (Main: ResourcefulConfig, SkyHanni/MoulConfig, SBO, Butcher, Odin, features and merging, search;
           YaclTest: YACL/Skyblocker; TrackerTest: the Mining Tracker;
           ViewTest: clicks through the menu)
preview/  renders the hub's layout code to PNGs with Java2D (needs the Minecraft 26.2 jar for the font and item icons,
          and a settings.tsv of sample data)
