package app.fittracker.domain

data class Forest(val trees: Int, val growth: Int) {
    companion object {
        const val SETS_PER_TREE = 3
        fun fromSets(sets: Int) = Forest(sets / SETS_PER_TREE, sets % SETS_PER_TREE)
    }
}
