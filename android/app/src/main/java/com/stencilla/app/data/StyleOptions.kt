package com.stencilla.app.data

import com.stencilla.app.ui.components.ChipOption
import com.stencilla.app.ui.components.swatch

/** Options whose stored value is the label in lower case with underscores. */
private fun options(vararg labels: String) =
    labels.map { ChipOption(it.lowercase().replace(" / ", "_").replace(' ', '_'), it) }

/** Options stored as plain words, the way the comma-separated colour fields already are. */
private fun words(vararg labels: String) = labels.map { ChipOption(it.lowercase(), it) }

object StyleOptions {

    val genders = listOf(
        ChipOption("male", "Male"),
        ChipOption("female", "Female"),
        ChipOption("non_binary", "Non-binary"),
        ChipOption("prefer_not_to_say", "Prefer not to say"),
    )

    val lifestyles = listOf(
        ChipOption("college", "College"),
        ChipOption("corporate_job", "Corporate job"),
        ChipOption("business_owner", "Business owner"),
        ChipOption("creative_freelance", "Creative / freelance"),
        ChipOption("general_casual", "General / casual"),
        ChipOption("work_from_home", "Work from home"),
        ChipOption("active_outdoor", "Active / outdoor"),
        ChipOption("parent_home", "Parent / home"),
        ChipOption("frequent_traveller", "Frequent traveller"),
    )

    val bodyTypes = listOf(
        ChipOption("slim", "Slim"),
        ChipOption("athletic", "Athletic"),
        ChipOption("average", "Average"),
        ChipOption("broad", "Broad"),
        ChipOption("plus_size", "Plus size"),
        ChipOption("curvy", "Curvy"),
        ChipOption("petite", "Petite"),
        ChipOption("tall", "Tall"),
        ChipOption("muscular", "Muscular"),
    )

    val skinTones = listOf(
        ChipOption("fair", "Fair"),
        ChipOption("light", "Light"),
        ChipOption("medium", "Medium"),
        ChipOption("olive", "Olive"),
        ChipOption("tan", "Tan"),
        ChipOption("deep", "Deep"),
        ChipOption("dark", "Dark"),
    )

    val styleGoals = listOf(
        ChipOption("minimal_chic", "Minimal chic"),
        ChipOption("elevated_casual", "Elevated casual"),
        ChipOption("streetwear", "Streetwear"),
        ChipOption("classic_formal", "Classic formal"),
        ChipOption("sporty", "Sporty"),
        ChipOption("bohemian", "Bohemian"),
        ChipOption("vintage", "Vintage"),
        ChipOption("preppy", "Preppy"),
        ChipOption("romantic", "Romantic"),
        ChipOption("edgy", "Edgy"),
        ChipOption("traditional", "Traditional / ethnic"),
        ChipOption("indo_western", "Indo-western"),
    )
    val preferredFits = listOf(ChipOption("slim", "Slim"), ChipOption("regular", "Regular"), ChipOption("relaxed", "Relaxed"), ChipOption("oversized", "Oversized"), ChipOption("tailored", "Tailored"))
    val comfortPriorities = listOf(ChipOption("low", "Style first"), ChipOption("balanced", "Balanced"), ChipOption("high", "Comfort first"))
    val formalityPreferences = listOf(ChipOption("casual", "Casual"), ChipOption("smart_casual", "Smart casual"), ChipOption("polished", "Polished"), ChipOption("formal", "Formal"))
    val modestyPreferences = listOf(ChipOption("open", "More open"), ChipOption("balanced", "Balanced"), ChipOption("covered", "More covered"))

    // Body & fit
    val bodyShapes = options("Rectangle", "Triangle", "Inverted triangle", "Hourglass", "Oval", "Trapezoid")
    val clothingSizes = listOf("XXS", "XS", "S", "M", "L", "XL", "XXL", "3XL", "4XL", "5XL").map { ChipOption(it, it) }

    // Appearance
    val undertones = options("Cool", "Neutral", "Warm", "Not sure")
    val hairColors = options("Black", "Dark brown", "Light brown", "Blonde", "Red", "Grey", "White", "Coloured")
    val hairLengths = options("Shaved / bald", "Short", "Medium", "Long")

    // Preferences
    val metals = options("Gold", "Silver", "Rose gold", "Mixed", "None")
    val accessories = options("Watch", "Ring", "Necklace", "Earrings", "Bracelet", "Belt", "Sunglasses", "Glasses", "Hat / cap", "Scarf", "Tie", "Bag")
    val colors = words("Black", "White", "Grey", "Navy", "Blue", "Green", "Olive", "Brown", "Beige", "Cream", "Red", "Maroon", "Pink", "Purple", "Orange", "Yellow", "Gold", "Silver")
        .map { it.copy(swatch = swatch(it.value)) }
    val patterns = options("Solid", "Striped", "Checked", "Floral", "Printed", "Polka dot", "Graphic", "Embroidered", "Textured")
    val materials = options("Cotton", "Linen", "Denim", "Wool", "Silk", "Leather", "Polyester", "Rayon", "Knit", "Fleece", "Suede", "Metal")
    val usualOccasions = options("Office", "Campus", "Meetings", "Parties", "Dates", "Weddings", "Festivals", "Gym", "Travel", "Errands", "At home")
    val weekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").map { ChipOption(it.lowercase(), it) }
    val climates = options("Hot and dry", "Hot and humid", "Mild", "Cold", "Four seasons")
    val budgets = options("Budget", "Mid-range", "Premium", "Luxury")

    // Clothing items: same values the AI tagger is told to use (see find_pieces in groq_service.py)
    val itemCategories = options("Top", "Bottom", "Dress", "Outerwear", "Shoes", "Bag", "Watch", "Jewelry", "Belt", "Eyewear", "Headwear", "Scarf", "Accessory")
    val bottomFits = options("Skinny", "Slim", "Straight", "Tapered", "Bootcut", "Flared", "Wide leg", "Baggy")
    private val upperFits = options("Slim", "Fitted", "Regular", "Relaxed", "Loose", "Oversized")

    /** The fits that make sense for a kind of clothing; none for shoes, watches and so on. */
    fun itemFits(category: String?): List<ChipOption> = when (category) {
        "bottom" -> bottomFits
        "top", "dress", "outerwear" -> upperFits
        else -> emptyList()
    }

    /** Common types for a kind of clothing. The AI, or the owner by typing, can also name another one. */
    fun itemTypes(category: String?): List<ChipOption> = when (category) {
        "top" -> words(
            "T-shirt", "Long-sleeve t-shirt", "Polo shirt", "Henley", "Tank top", "Crop top", "Oxford shirt", "Dress shirt", "Casual shirt", "Denim shirt",
            "Flannel shirt", "Camp-collar shirt", "Overshirt", "Blouse", "Tunic", "Kurta", "Sweater", "Cardigan", "Sweatshirt", "Hoodie", "Vest",
        )
        "bottom" -> words(
            "Jeans", "Chinos", "Dress trousers", "Cargo pants", "Joggers", "Track pants", "Leggings", "Linen pants", "Culottes", "Palazzo pants",
            "Shorts", "Denim shorts", "Mini skirt", "Midi skirt", "Maxi skirt", "Pleated skirt", "Churidar", "Salwar", "Dhoti",
        )
        "dress" -> words(
            "Shirt dress", "T-shirt dress", "A-line dress", "Bodycon dress", "Wrap dress", "Slip dress", "Sundress", "Sheath dress", "Maxi dress", "Gown",
            "Jumpsuit", "Romper", "Saree", "Lehenga", "Anarkali", "Kurta set",
        )
        "outerwear" -> words(
            "Blazer", "Suit jacket", "Denim jacket", "Leather jacket", "Bomber jacket", "Biker jacket", "Puffer jacket", "Windbreaker", "Fleece jacket",
            "Trench coat", "Overcoat", "Parka", "Raincoat", "Gilet", "Nehru jacket", "Sherwani", "Shrug",
        )
        "shoes" -> words(
            "Sneakers", "Running shoes", "Loafers", "Oxfords", "Derbies", "Monk straps", "Chelsea boots", "Ankle boots", "Knee-high boots", "Hiking boots",
            "Pumps", "Stilettos", "Block heels", "Wedges", "Ballet flats", "Sandals", "Slides", "Flip-flops", "Espadrilles", "Juttis", "Kolhapuris",
        )
        "bag" -> words("Tote", "Backpack", "Crossbody bag", "Shoulder bag", "Handbag", "Clutch", "Messenger bag", "Laptop bag", "Duffel bag", "Belt bag")
        "watch" -> words("Analog watch", "Digital watch", "Smartwatch", "Chronograph", "Dive watch", "Dress watch")
        "jewelry" -> words("Ring", "Necklace", "Chain", "Pendant", "Stud earrings", "Hoop earrings", "Drop earrings", "Jhumkas", "Bracelet", "Bangle", "Anklet", "Brooch")
        "belt" -> words("Dress belt", "Casual belt", "Braided belt", "Canvas belt", "Chain belt")
        "eyewear" -> words("Aviators", "Wayfarers", "Round glasses", "Rectangular glasses", "Cat-eye glasses", "Clubmasters", "Sports sunglasses")
        "headwear" -> words("Baseball cap", "Beanie", "Bucket hat", "Fedora", "Sun hat", "Beret", "Turban")
        "scarf" -> words("Scarf", "Stole", "Shawl", "Dupatta", "Silk square", "Muffler")
        "accessory" -> words("Tie", "Bow tie", "Pocket square", "Cufflinks", "Gloves", "Socks", "Suspenders", "Hair accessory")
        else -> emptyList()
    }

    private val sleeves = "Sleeves" to words("Sleeveless", "Spaghetti straps", "Cap", "Short", "Elbow length", "Three-quarter", "Long", "Raglan, long", "Puff", "Bell", "Rolled up")
    private val cuffs = "Cuffs" to words("Plain", "One button", "Two buttons", "French cuffs", "Ribbed", "Elastic")
    private val hem = "Hem" to words("Straight", "Curved", "High-low", "Ribbed", "Side slits", "Asymmetric", "Raw")
    private val distressing = "Distressing" to words("No rips", "Light fading", "Ripped knees", "Heavily ripped", "Frayed hem")

    /** Common answers for the details the AI looks for, by the name it gives them (see _DETAILS in groq_service.py). */
    fun itemDetails(category: String?): List<Pair<String, List<ChipOption>>> = when (category) {
        "top" -> listOf(
            "Neckline" to words(
                "Crew neck", "V-neck", "Scoop neck", "Boat neck", "Square neck", "Henley neck", "Mock neck", "Turtleneck", "Off-shoulder", "Halter neck", "Hood",
                "Polo collar", "Point collar", "Spread collar", "Button-down collar", "Band collar", "Camp collar", "Wing collar", "Peter Pan collar",
            ),
            sleeves, cuffs,
            "Closure" to words("Pullover", "Full button front", "Two-button placket", "Three-button placket", "Hidden buttons", "Snap buttons", "Half zip", "Full zip", "Wrap", "Back zip"),
            "Pockets" to words("No pockets", "One chest pocket", "Two chest pockets", "Kangaroo pocket", "Side pockets"),
            hem, "Length" to words("Cropped", "At the waist", "At the hip", "Below the hip", "At the knee"),
        )
        "bottom" -> listOf(
            "Waist" to words("Low rise", "Mid rise", "High rise", "Elastic waistband", "Drawstring waist", "Single pleats", "Double pleats", "Paperbag waist"),
            "Closure" to words("Button and zip fly", "Button fly", "Hook and zip", "Side zip", "Drawstring", "Pull-on"),
            "Wash" to words("Light wash", "Mid wash", "Dark wash", "Raw indigo", "Black", "Grey wash", "White", "Acid wash", "Stone wash"),
            distressing,
            "Pockets" to words("Five pockets", "Slant pockets", "Cargo pockets", "Patch pockets", "Back welt pockets", "No pockets"),
            "Hem" to words("Plain", "Turn-up cuffs", "Rolled", "Raw", "Elastic cuffs", "Split hem", "Zip hem"),
            "Length" to words("Above the knee", "At the knee", "Mid calf", "Cropped at the ankle", "Ankle length", "Full length", "Floor length"),
        )
        "dress" -> listOf(
            "Neckline" to words(
                "Crew neck", "V-neck", "Scoop neck", "Square neck", "Boat neck", "Sweetheart", "Halter neck", "Off-shoulder", "One-shoulder", "Strapless",
                "High neck", "Shirt collar", "Band collar",
            ),
            sleeves, "Closure" to words("Pull-on", "Back zip", "Side zip", "Full button front", "Wrap tie", "Back hooks", "Draped"),
            "Waist" to words("Natural waist", "Empire waist", "Drop waist", "Belted", "Elastic waist", "No waist seam"),
            hem, "Length" to words("Mini", "At the knee", "Midi", "Ankle length", "Floor length"),
        )
        "outerwear" -> listOf(
            "Neckline" to words("Notch lapel", "Peak lapel", "Shawl lapel", "Shirt collar", "Stand collar", "Ribbed collar", "Biker collar", "Hood", "Fur-trimmed hood", "Collarless"),
            sleeves, cuffs,
            "Closure" to words("One button", "Two buttons", "Three buttons", "Double-breasted", "Full zip", "Asymmetric zip", "Snap buttons", "Toggles", "Belted", "Open front"),
            "Pockets" to words("Flap pockets", "Patch pockets", "Welt pockets", "Zip pockets", "Chest and side pockets", "No pockets"),
            "Length" to words("Cropped", "At the waist", "At the hip", "Mid thigh", "At the knee", "Below the knee"),
        )
        "shoes" -> listOf(
            "Height" to words("Low top", "Mid top", "High top", "Ankle high", "Knee high"),
            "Toe" to words("Round toe", "Pointed toe", "Square toe", "Almond toe", "Open toe", "Peep toe", "Cap toe"),
            "Heel" to words("Flat", "Low block heel, 3 cm", "Block heel, 6 cm", "Kitten heel, 4 cm", "Stiletto, 9 cm", "Wedge", "Platform"),
            "Sole" to words("Thin flat sole", "Rubber cupsole", "Chunky sole", "Running sole", "Lug sole", "Gum sole", "Leather sole"),
            "Closure" to words("Laces", "Slip-on", "Velcro straps", "Buckle", "Ankle strap", "Side zip", "Elastic sides", "Double monk strap"),
        )
        "watch" -> listOf(
            "Shape" to words("Round case", "Square case", "Rectangular case", "Tonneau case"),
            "Strap" to words("Leather strap", "Metal bracelet", "Mesh band", "Rubber strap", "Fabric strap"),
        )
        "bag" -> listOf(
            "Size" to words("Mini", "Small", "Medium", "Large"),
            "Strap" to words("Top handles", "Shoulder strap", "Crossbody strap", "Chain strap", "Two back straps", "No strap"),
        )
        "eyewear" -> listOf("Shape" to words("Aviator", "Wayfarer", "Round", "Rectangular", "Square", "Cat-eye", "Oval"))
        else -> emptyList()
    }
    val itemFormalities = options("Casual", "Smart casual", "Business casual", "Formal", "Athletic", "Loungewear")
    val conditions = options("New", "Good", "Worn", "Needs repair")
    val availabilities = options("Available", "Unavailable", "Lent out")
    val laundryStates = options("Clean", "To wash", "Drying", "Stored")
    val itemSeasons = options("All season", "Spring", "Summer", "Autumn", "Winter")

    val occasions = listOf(
        ChipOption("casual", "Casual"),
        ChipOption("work", "Work"),
        ChipOption("business", "Business"),
        ChipOption("interview", "Interview"),
        ChipOption("formal", "Formal"),
        ChipOption("wedding", "Wedding"),
        ChipOption("party", "Party"),
        ChipOption("date", "Date"),
        ChipOption("travel", "Travel"),
        ChipOption("college", "College"),
    )

    val dressCodes = listOf(
        ChipOption("unspecified", "No preference"),
        ChipOption("casual", "Casual"),
        ChipOption("smart_casual", "Smart casual"),
        ChipOption("business_casual", "Business casual"),
        ChipOption("business_formal", "Business formal"),
        ChipOption("cocktail", "Cocktail"),
        ChipOption("black_tie", "Black tie"),
        ChipOption("traditional", "Traditional / cultural"),
    )

    val weatherConditions = listOf(
        ChipOption("Sunny", "Sunny"),
        ChipOption("Cloudy", "Cloudy"),
        ChipOption("Rainy", "Rainy"),
        ChipOption("Windy", "Windy"),
        ChipOption("Snowy", "Snowy"),
    )
}
