package dev.clean.play.game

/**
 * Words and short phrases for Charades, written for this app (D-043). Easy to act without
 * talking, family-friendly, generic: no film, book, song or brand names. Plain ASCII, no
 * ";", "," or "=" (the view's separators). The owner reviews these before the family night.
 */
object CharadesWords {
    class Category(val name: String, val words: List<String>)

    val categories: List<Category> = listOf(
        Category(
            "Action",
            listOf(
                "Brushing your teeth", "Swimming", "Riding a bike", "Juggling", "Climbing a ladder",
                "Tying your shoelaces", "Flying a kite", "Baking a cake", "Walking a dog", "Blowing up a balloon",
                "Reading a book", "Taking a photo", "Washing the dishes", "Sneezing", "Yawning",
                "Fishing", "Painting a wall", "Playing the piano", "Rowing a boat", "Skipping rope",
                "Building a snowman", "Making the bed", "Ironing a shirt", "Eating spaghetti", "Opening a present",
                "Brushing your hair", "Waking up late", "Planting a seed", "Carrying a heavy box", "Hammering a nail",
                "Typing on a computer", "Dancing", "Whistling", "Having hiccups", "Mopping the floor",
                "Peeling a banana", "Putting on a coat", "Driving a car", "Climbing a mountain", "Walking on ice",
            ),
        ),
        Category(
            "Animal",
            listOf(
                "Elephant", "Monkey", "Kangaroo", "Penguin", "Snake",
                "Giraffe", "Frog", "Lion", "Chicken", "Crab",
                "Rabbit", "Horse", "Dog", "Cat", "Fish",
                "Bird", "Bear", "Duck", "Shark", "Octopus",
                "Butterfly", "Spider", "Cow", "Pig", "Owl",
                "Gorilla", "Crocodile", "Turtle", "Snail", "Bee",
                "Dolphin", "Flamingo", "Squirrel", "Mouse", "Tiger",
                "Sheep", "Bat", "Seal", "Camel", "Worm",
            ),
        ),
        Category(
            "Job",
            listOf(
                "Doctor", "Firefighter", "Teacher", "Chef", "Pilot",
                "Police officer", "Dentist", "Hairdresser", "Farmer", "Painter",
                "Builder", "Mail carrier", "Astronaut", "Lifeguard", "Waiter",
                "Photographer", "Magician", "Clown", "Bus driver", "Nurse",
                "Plumber", "Gardener", "Scientist", "Singer", "Security guard",
                "Referee", "Cashier", "Librarian", "Tailor", "Window cleaner",
                "Vet", "Baker", "Orchestra conductor", "Judge", "Lumberjack",
                "Mechanic", "Zookeeper", "Ballet dancer", "Weather presenter", "Taxi driver",
            ),
        ),
        Category(
            "Sport",
            listOf(
                "Football", "Basketball", "Tennis", "Golf", "Bowling",
                "Boxing", "Skiing", "Surfing", "Ice skating", "Baseball",
                "Volleyball", "Table tennis", "Diving", "Karate", "Archery",
                "Horse riding", "Rock climbing", "Skateboarding", "Gymnastics", "Weightlifting",
                "Running a race", "High jump", "Long jump", "Hockey", "Badminton",
                "Rugby", "Sailing", "Snowboarding", "Fencing", "Wrestling",
                "Canoeing", "Yoga", "Darts", "Pole vault", "Hurdles",
                "Relay race", "Water skiing", "Cricket", "Tug of war", "Hula hoop",
            ),
        ),
        Category(
            "Thing",
            listOf(
                "Umbrella", "Toothbrush", "Telephone", "Scissors", "Tent",
                "Candle", "Alarm clock", "Camera", "Pillow", "Hairdryer",
                "Vacuum cleaner", "Washing machine", "Lamp", "Key", "Door",
                "Mirror", "Fridge", "Kettle", "Spoon", "Sandwich",
                "Ice cream", "Rubber gloves", "Backpack", "Balloon", "Toaster",
                "Remote control", "Shoe", "Hat", "Guitar", "Pizza",
                "Bathtub", "Watch", "Computer", "Sunglasses", "Pencil",
                "Broom", "Chair", "Trampoline", "Wheelbarrow", "Suitcase",
            ),
        ),
    )

    /** Every word with its category name. */
    val all: List<Pair<String, String>> = categories.flatMap { c -> c.words.map { c.name to it } }
}
