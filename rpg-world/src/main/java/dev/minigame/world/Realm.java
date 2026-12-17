package dev.minigame.world;

import java.util.List;

/** The kinds of country the world is made of, from the gentle heart of it to the harsh edges. */
public enum Realm {
    HEARTLANDS("Green fields and safe roads", "The ", "Heartlands"),
    GREENWOOD("Sunlit woods", "", "Fernwood", "Brackenwood", "Larkwood", "Oakhollow"),
    VELD("Golden grass as far as you can see", "The ", "Golden Veld", "Amber Plains", "Lion Steppe", "Sunfields"),
    BLOOMVALE("Hills of falling blossom", "", "Bloomvale", "Petalmere", "Rosemoor", "Blossomfell"),
    LAKELANDS("A thousand quiet waters", "The ", "Mirror Lakes", "Silver Meres", "Heron Waters", "Reedlands"),
    HIGHLANDS("Steep, stony and windswept", "The ", "Stonefang Highlands", "Grey Teeth", "Eagle Heights", "Windscar"),
    ELDERWOOD("Trees older than any kingdom", "", "Elderwood", "Nightbough", "Ravenholt", "Grimwood"),
    DUNES("Nothing but sand and sun", "The ", "Sea of Dunes", "Burning Sands", "Bonewhite Waste", "Scorpion Sands"),
    MISTFEN("Watch your step", "", "Mistfen", "Witchmire", "Blackmarsh", "Sinking Fen"),
    JUNGLE("Hot, green and loud", "The ", "Emerald Deep", "Serpent Jungle", "Vinelands", "Parrot Wilds"),
    SKYLANDS("Islands hang in the clouds", "The ", "Skylands", "Drifting Isles", "Broken Sky", "Cloudreach"),
    FROSTSPIRE("The cold here kills", "", "Frostspire", "Winterhorn", "Icemaw", "Palefrost"),
    FROSTPINE("Snow lies deep between the pines", "", "Frostpine", "Whitewood", "Snowhollow", "Wolfpine"),
    ASHLANDS("A mountain of fire smokes above it all", "The ", "Ashlands", "Cinder Waste", "Emberfall", "Scorched Reach"),
    GLOOMWOOD("Something in the trees is watching", "", "Gloomwood", "Hollowpine", "Whisperwood", "Silent Wood"),
    REDROCK("Painted cliffs and dry canyons", "", "Redrock", "Copper Canyons", "Rustlands", "Sunset Mesas"),
    SEA("Deep water", "The ", "Open Sea"),

    CINDERFIELDS("Everything here has burned before", "The ", "Cinderfields", "Brimstone Reach", "Furnace Lands", "Red Hollows"),
    SOULVALE("The sand remembers every step", "", "Soulvale", "Wailing Hollow", "Bonesands", "The Long Grief"),
    CRIMSONWOOD("A forest that eats", "The ", "Crimson Wood", "Bloodcap Forest", "Red Thicket"),
    WARPWOOD("Almost peaceful. Almost.", "The ", "Warped Wood", "Teal Deep", "Strangewood"),
    BLACKDELTA("Stone that was fire yesterday", "The ", "Black Delta", "Basalt Teeth", "Smoking Flats"),

    VOIDHEART("She is waiting", "The ", "Voidheart"),
    CHORUSGARDENS("They grow towards nothing", "The ", "Chorus Gardens", "Purple Orchards", "Endless Groves"),
    DUSKFLATS("A long way to see, and nothing there", "The ", "Duskflats", "Pale Expanse", "Quiet Plain"),
    SHARDS("Mind the gaps", "The ", "Shards", "Broken Shore", "Scattered Stones"),
    CRYSTALREACH("The stones are singing", "The ", "Crystal Reach", "Singing Spires", "Violet Crown");

    private final String mood;
    private final String article;
    private final List<String> names;

    Realm(String mood, String article, String... names) {
        this.mood = mood;
        this.article = article;
        this.names = List.of(names);
    }

    /** Too hot for rivers: no water runs through. */
    public boolean hot() {
        return this == DUNES || this == REDROCK || this == ASHLANDS;
    }

    /** A line about the place. */
    public String mood() {
        return mood;
    }

    /** What one particular stretch of it is called. */
    public String name(int which) {
        return article + names.get(Math.floorMod(which, names.size()));
    }
}
