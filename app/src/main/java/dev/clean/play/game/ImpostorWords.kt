package dev.clean.play.game

/**
 * Secret words for Impostor, written for this app (D-043). Family-friendly, well known to
 * all ages, and different enough inside a category that one-word clues can tell them
 * apart. Plain letters and spaces only (the view's separators are ; , and =).
 * The owner reviews this list before the family night.
 */
object ImpostorWords {
    class Category(val name: String, val words: List<String>)

    val categories: List<Category> = listOf(
        Category("Animal", listOf(
            "Elephant", "Penguin", "Giraffe", "Kangaroo", "Octopus", "Owl", "Snail", "Shark", "Camel", "Zebra",
            "Frog", "Bat", "Peacock", "Turtle", "Squirrel", "Crocodile", "Bee", "Horse", "Panda", "Flamingo",
        )),
        Category("Food", listOf(
            "Pizza", "Pancakes", "Spaghetti", "Popcorn", "Sushi", "Taco", "Soup", "Toast", "Ice cream", "Watermelon",
            "Burger", "Cheese", "Banana", "Cereal", "Birthday cake", "Hot dog", "Salad", "Pie", "Lemon", "Chocolate",
        )),
        Category("Place", listOf(
            "Beach", "Library", "Airport", "Hospital", "Zoo", "Castle", "Farm", "Desert", "Museum", "Supermarket",
            "Cinema", "Swimming pool", "Jungle", "Bakery", "Campsite", "School", "Volcano", "Island", "Train station", "Playground",
        )),
        Category("Job", listOf(
            "Teacher", "Firefighter", "Pilot", "Chef", "Doctor", "Farmer", "Astronaut", "Dentist", "Plumber", "Police officer",
            "Artist", "Hairdresser", "Mail carrier", "Lifeguard", "Vet", "Builder", "Librarian", "Magician", "Baker", "Judge",
        )),
        Category("Sport", listOf(
            "Soccer", "Basketball", "Tennis", "Swimming", "Skiing", "Golf", "Bowling", "Baseball", "Boxing", "Surfing",
            "Ice skating", "Volleyball", "Cycling", "Gymnastics", "Fishing", "Karate", "Hockey", "Skateboarding", "Rowing", "Darts",
        )),
        Category("Thing at home", listOf(
            "Toothbrush", "Pillow", "Fridge", "Mirror", "Umbrella", "Candle", "Clock", "Bathtub", "Ladder", "Toaster",
            "Doorbell", "Vacuum cleaner", "Blanket", "Spoon", "Lamp", "Washing machine", "Couch", "Scissors", "Key", "Teapot",
        )),
        Category("Weather and nature", listOf(
            "Rainbow", "Thunder", "Snowman", "Waterfall", "Tornado", "Fog", "Sunset", "Earthquake", "Icicle", "Puddle",
            "Mountain", "Cave", "River", "Moon", "Lightning", "Forest", "Wave", "Hail", "Star", "Mud",
        )),
        Category("Transport", listOf(
            "Bicycle", "Helicopter", "Submarine", "Rocket", "Tractor", "Canoe", "Bus", "Ambulance", "Hot air balloon", "Skateboard",
            "Train", "Sailboat", "Motorbike", "Taxi", "Scooter", "Fire truck", "Cable car", "Ferry", "Horse and cart", "Jet ski",
        )),
        Category("Clothing", listOf(
            "Sock", "Raincoat", "Pajamas", "Crown", "Scarf", "Swimsuit", "Mittens", "Tie", "Sneakers", "Bathrobe",
            "Hat", "Apron", "Wedding dress", "Sunglasses", "Boots", "Belt", "Hoodie", "Tutu", "Helmet", "Slippers",
        )),
        Category("Party", listOf(
            "Balloon", "Birthday candle", "Pinata", "Fireworks", "Costume", "Present", "Confetti", "Dancing", "Karaoke", "Party hat",
            "Lemonade", "Magic trick", "Musical chairs", "Wrapping paper", "Cupcake", "Streamers", "Photo booth", "Barbecue", "Bonfire", "Card game",
        )),
        Category("Fairy tale", listOf(
            "Dragon", "Wizard", "Princess", "Giant", "Witch", "Mermaid", "Unicorn", "Troll", "Knight", "Fairy",
            "Magic wand", "Treasure", "Talking mirror", "Glass slipper", "Pirate", "Ghost", "Robot", "Gingerbread house", "Beanstalk", "Flying carpet",
        )),
        Category("Instrument", listOf(
            "Piano", "Drum", "Guitar", "Violin", "Trumpet", "Harp", "Flute", "Tambourine", "Accordion", "Bagpipes",
            "Xylophone", "Harmonica", "Triangle", "Saxophone", "Cello", "Banjo", "Recorder", "Cymbals", "Organ", "Ukulele",
        )),
        Category("Hobby", listOf(
            "Gardening", "Knitting", "Painting", "Baking", "Camping", "Reading", "Photography", "Fishing trip", "Jigsaw puzzle", "Bird watching",
            "Chess", "Hiking", "Singing", "Pottery", "Video games", "Juggling", "Origami", "Kite flying", "Stamp collecting", "Yoga",
        )),
        Category("Body", listOf(
            "Elbow", "Eyebrow", "Knee", "Tooth", "Tongue", "Thumb", "Belly button", "Ear", "Nose", "Heel",
            "Shoulder", "Hair", "Fingernail", "Chin", "Ankle", "Wrist", "Eyelash", "Heart", "Lips", "Toe",
        )),
        Category("Holiday", listOf(
            "Snowball fight", "Sandcastle", "Road trip", "Cruise ship", "Theme park", "Ski lift", "Postcard", "Suitcase", "Passport", "Hotel",
            "Tent", "Sunscreen", "Souvenir", "Picnic", "Map", "Aquarium", "Roller coaster", "Lighthouse", "Campfire", "Boat trip",
        )),
    )
}
