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

    // Clothing items: same values the AI tagger is told to use (see tag_clothing_item in groq_service.py)
    val itemCategories = options("Top", "Bottom", "Dress", "Outerwear", "Shoes", "Bag", "Watch", "Jewelry", "Belt", "Eyewear", "Headwear", "Scarf", "Accessory")
    val bottomFits = options("Skinny", "Slim", "Straight", "Tapered", "Bootcut", "Flared", "Wide leg", "Baggy")
    private val upperFits = options("Slim", "Fitted", "Regular", "Relaxed", "Loose", "Oversized")

    /** The fits that make sense for a kind of clothing; none for shoes, watches and so on. */
    fun itemFits(category: String?): List<ChipOption> = when (category) {
        "bottom" -> bottomFits
        "top", "dress", "outerwear" -> upperFits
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
