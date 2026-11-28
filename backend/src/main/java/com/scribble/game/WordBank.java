package com.scribble.game;

import java.security.SecureRandom;

/** Built-in word list; add your own words to this array whenever you like. */
public final class WordBank {

    private static final String[] WORDS = {
            "apple", "bicycle", "camera", "dragon", "elephant", "fire truck", "guitar",
            "hamburger", "ice cream", "jungle", "kangaroo", "lighthouse", "mountain",
            "nose", "ocean", "pizza", "quilt", "rainbow", "spaceship", "turtle",
            "umbrella", "volcano", "waterfall", "xylophone", "yacht", "zebra",
            "airplane", "backpack", "candle", "dinosaur", "engine", "football",
            "garden", "helicopter", "island", "jellyfish", "keyboard", "library",
            "microscope", "night sky", "orange", "penguin", "queen", "rocket",
            "sandwich", "telephone", "uniform", "violin", "windmill", "zoo",
            "anchor", "bridge", "castle", "diamond", "eclipse", "fountain",
            "globe", "hammer", "igloo", "jacket", "kite", "ladder", "moon",
            "needle", "octopus", "puppet", "quasar", "river", "sailboat",
            "telescope", "unicorn", "valley", "waffle", "yoga", "zipper",
            "asteroid", "basketball", "cloud", "dolphin", "escalator", "forest",
            "gravity", "honey bee", "instagram", "jigsaw", "knight", "lightning",
            "magnet", "notebook", "oven", "pyramid", "raincoat", "sunflower",
            "traffic light", "utensils", "videogame", "wheelchair", "xray", "yo-yo",
            "ambulance", "bookstore", "coffee cup", "doorbell", "elevator", "fishing rod",
            "goldfish", "hot air balloon", "intersection", "juice", "karaoke", "laptop",
            "mailbox", "north pole", "origami", "parachute", "quilt", "refrigerator",
            "skateboard", "tornado", "underwater", "vacuum cleaner", "website", "xbox",
            "yellow submarine", "zombie", "album", "bubble", "crayon", "doughnut",
            "eyeglasses", "fireplace", "greenhouse", "helmet", "iron", "jellybean",
            "kettle", "lemonade", "mushroom", "napkin", "owl", "pencil",
            "quill", "roller coaster", "snowman", "toaster", "vase", "wizard",
            "yarn", "zookeeper", "aquarium", "bowling", "cactus", "dance",
            "earthworm", "fairy", "geyser", "hot dog", "iguana", "jeep",
            "koala", "lobster", "merry go round", "narwhal", "oasis", "peacock"
    };

    private static final SecureRandom RANDOM = new SecureRandom();

    private WordBank() {
    }

    public static String random() {
        return WORDS[RANDOM.nextInt(WORDS.length)];
    }

    public static int size() {
        return WORDS.length;
    }
}
