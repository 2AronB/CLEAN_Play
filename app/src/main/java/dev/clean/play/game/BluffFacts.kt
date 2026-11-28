package dev.clean.play.game

/** One true fact with a blank ("___") and the short answer that fills it. */
data class BluffFact(val text: String, val answer: String)

/**
 * Facts for Bluff, written for this app. Only facts that are well established and easy to
 * check, with a short surprising answer. Plain ASCII; no ";" in the facts and no ";" ","
 * "=" "|" in the answers (the view's separators). The owner reviews these before the
 * family night; ones worth a second look are listed in docs/f2/bluff.md.
 */
object BluffFacts {
    private fun f(text: String, answer: String) = BluffFact(text, answer)

    val all: List<BluffFact> = listOf(
        // Animal names
        f("The national animal of Scotland is the ___.", "unicorn"),
        f("A group of flamingos is called a ___.", "flamboyance"),
        f("A group of crows is called a ___.", "murder"),
        f("A group of owls is called a ___.", "parliament"),
        f("Platypuses are mammals that lay ___.", "eggs"),
        f("A group of hippos is called a ___.", "bloat"),
        f("A group of rhinos is called a ___.", "crash"),
        f("A group of zebras is called a ___.", "dazzle"),
        f("A group of giraffes is called a ___.", "tower"),
        f("A group of ferrets is called a ___.", "business"),
        f("A group of porcupines is called a ___.", "prickle"),
        f("A group of kittens is called a ___.", "kindle"),
        f("A young hare is called a ___.", "leveret"),
        f("A baby puffin is called a ___.", "puffling"),
        f("A baby echidna is called a ___.", "puggle"),
        f("A baby hedgehog is called a ___.", "hoglet"),
        f("A young swan is called a ___.", "cygnet"),
        // Animal bodies and habits
        f("An octopus has ___ hearts.", "three"),
        f("Octopus blood is ___.", "blue"),
        f("The largest organ of the human body is the ___.", "skin"),
        f("Wombat poop is shaped like ___.", "cubes"),
        f("Butterflies taste with their ___.", "feet"),
        f("Crickets have their ears on their ___.", "legs"),
        f("Under its white fur a polar bear's skin is ___.", "black"),
        f("Under their fur tigers have striped ___.", "skin"),
        f("Cats have no taste buds for anything ___.", "sweet"),
        f("An ostrich's eye is bigger than its ___.", "brain"),
        f("Owls cannot move their ___.", "eyes"),
        f("Dolphins sleep with one ___ open.", "eye"),
        f("Horses cannot breathe through their ___.", "mouths"),
        f("The tallest kind of tree on Earth is the coast ___.", "redwood"),
        f("A camel's hump stores ___.", "fat"),
        f("In seahorses it is the ___ that gives birth.", "father"),
        f("A snail's mouth has thousands of tiny ___.", "teeth"),
        f("The planet that spins tipped over on its side is ___.", "Uranus"),
        f("A flamingo eats with its head ___.", "upside down"),
        f("Honeybees tell each other where food is by ___.", "dancing"),
        f("The fastest animal on Earth, in a dive, is the ___.", "peregrine falcon"),
        f("The shortest war in history lasted about 38 ___.", "minutes"),
        f("The first animal to orbit the Earth was a dog called ___.", "Laika"),
        // Food and plants
        f("Botanically a banana is a ___.", "berry"),
        f("A bunch of bananas is called a ___.", "hand"),
        f("A single banana is called a ___.", "finger"),
        f("Because of the potassium in them, bananas are very slightly ___.", "radioactive"),
        f("The Statue of Liberty is green because its skin is made of ___.", "copper"),
        f("Vanilla comes from a kind of ___.", "orchid"),
        f("Cashew nuts grow hanging from a fruit called a cashew ___.", "apple"),
        f("A pineapple plant takes about two ___ to grow one pineapple.", "years"),
        // Space and science
        f("Venus spins so slowly that one turn on its axis takes longer than its ___.", "year"),
        f("The hottest planet in our solar system is ___.", "Venus"),
        f("Diamonds are made of pure ___.", "carbon"),
        f("Pluto is smaller than Earth's ___.", "Moon"),
        f("A day on Mars is called a ___.", "sol"),
        f("Light from the Sun takes about eight ___ to reach us.", "minutes"),
        f("The Moon is slowly moving ___ from Earth.", "away"),
        f("Sound travels about four times faster in ___ than in air.", "water"),
        f("In summer the Eiffel Tower grows a little ___.", "taller"),
        f("The chemical symbol for gold is ___.", "Au"),
        f("The only metal that is liquid at room temperature is ___.", "mercury"),
        f("Pencil lead is not lead at all but ___.", "graphite"),
        f("Golf has been played on the ___.", "Moon"),
        // The human body
        f("The smallest bone in the human body is in the ___.", "ear"),
        f("The hardest substance in the human body is tooth ___.", "enamel"),
        f("The space between your eyebrows is called the ___.", "glabella"),
        // Places
        f("The capital of Australia is ___.", "Canberra"),
        f("The smallest country in the world is ___.", "Vatican City"),
        f("The tallest waterfall in the world is ___ Falls.", "Angel"),
        f("The deepest lake in the world is Lake ___.", "Baikal"),
        f("Canada has more ___ than the rest of the world combined.", "lakes"),
        f("Nepal's flag is the only national flag that is not a ___.", "rectangle"),
        f("The only letter that does not appear in any US state name is ___.", "Q"),
        // Words, numbers and history
        f("The plastic tip on the end of a shoelace is called an ___.", "aglet"),
        f("The dot over a lowercase i is called a ___.", "tittle"),
        f("A sentence that uses every letter of the alphabet is called a ___.", "pangram"),
        f("The & sign is called an ___.", "ampersand"),
        f("The word alphabet comes from the first two letters of the ___ alphabet.", "Greek"),
        f("Roman numerals have no symbol for ___.", "zero"),
        f("Opposite sides of a standard die always add up to ___.", "seven"),
        f("Olympic gold medals are made mostly of ___.", "silver"),
        f("Velcro was invented after a walk where ___ stuck to a dog's fur.", "burrs"),
        f("The point on Earth farthest from its centre is the top of the mountain ___.", "Chimborazo"),
        f("The country with the most time zones is ___.", "France"),
        f("Leonardo da Vinci often wrote in ___ writing.", "mirror"),
        f("Beethoven kept composing music after he went ___.", "deaf"),
    )
}
