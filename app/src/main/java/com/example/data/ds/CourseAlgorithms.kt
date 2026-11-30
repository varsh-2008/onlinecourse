package com.example.data.ds

import com.example.data.db.CourseEntity

enum class SortField(val label: String) {
    FEATURED("Featured"),
    TITLE_ASC("Title (A-Z)"),
    FEE_LOW_HIGH("Fee: Low to High"),
    FEE_HIGH_LOW("Fee: High to Low"),
    SEATS_AVAILABLE("Most Seats Left"),
    CODE_ASC("Course Code")
}

enum class SortAlgorithm(val label: String) {
    QUICK_SORT("Quick Sort"),
    MERGE_SORT("Merge Sort")
}

data class SearchBenchmarkResult(
    val algorithmName: String,
    val matches: List<CourseEntity>,
    val comparisons: Int,
    val traceSteps: List<String>
)

data class SortBenchmarkResult(
    val algorithmName: String,
    val sortedCourses: List<CourseEntity>,
    val comparisons: Int,
    val operations: Int
)

/**
 * Searching and Sorting algorithms explicitly implemented on Lists
 * to satisfy the Data Structures project requirements.
 */
object CourseAlgorithms {

    /**
     * Linear Search O(n): scans the course catalog list sequentially.
     */
    fun linearSearch(courses: List<CourseEntity>, query: String): SearchBenchmarkResult {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) {
            return SearchBenchmarkResult(
                algorithmName = "Linear Search O(n)",
                matches = courses,
                comparisons = 0,
                traceSteps = listOf("Empty query: returned all ${courses.size} courses in catalog list.")
            )
        }
        val matches = mutableListOf<CourseEntity>()
        val trace = mutableListOf<String>()
        var comparisons = 0
        for (index in courses.indices) {
            val course = courses[index]
            comparisons++
            val hit = course.code.lowercase().contains(clean) ||
                course.title.lowercase().contains(clean) ||
                course.instructor.lowercase().contains(clean) ||
                course.category.lowercase().contains(clean)
            if (hit) {
                matches.add(course)
                trace.add("idx[$index] ${course.code}: MATCH")
            } else if (trace.size < 6) {
                trace.add("idx[$index] ${course.code}: skip")
            }
        }
        return SearchBenchmarkResult(
            algorithmName = "Linear Search O(n)",
            matches = matches,
            comparisons = comparisons,
            traceSteps = trace
        )
    }

    /**
     * Binary Search O(log n): sorts catalog list by course code, then performs binary search.
     */
    fun binarySearchByCode(courses: List<CourseEntity>, targetCode: String): SearchBenchmarkResult {
        val cleanCode = targetCode.trim().uppercase()
        if (cleanCode.isEmpty() || courses.isEmpty()) {
            return SearchBenchmarkResult(
                algorithmName = "Binary Search O(log n)",
                matches = emptyList(),
                comparisons = 0,
                traceSteps = listOf("Enter an exact course code (e.g., CS201) to trace Binary Search.")
            )
        }
        val sorted = mergeSort(courses, SortField.CODE_ASC).sortedCourses
        var low = 0
        var high = sorted.lastIndex
        var comparisons = 0
        val trace = mutableListOf<String>()

        while (low <= high) {
            val mid = low + (high - low) / 2
            val midCourse = sorted[mid]
            val midCode = midCourse.code.uppercase()
            comparisons++
            trace.add("low=$low high=$high mid=$mid -> checked $midCode")
            val cmp = midCode.compareTo(cleanCode)
            when {
                cmp == 0 -> {
                    trace.add("FOUND $midCode at sorted index $mid in $comparisons comparisons!")
                    return SearchBenchmarkResult(
                        algorithmName = "Binary Search O(log n)",
                        matches = listOf(midCourse),
                        comparisons = comparisons,
                        traceSteps = trace
                    )
                }
                cmp < 0 -> low = mid + 1
                else -> high = mid - 1
            }
        }
        trace.add("Not found after $comparisons comparisons.")
        return SearchBenchmarkResult(
            algorithmName = "Binary Search O(log n)",
            matches = emptyList(),
            comparisons = comparisons,
            traceSteps = trace
        )
    }

    fun sortCourses(
        courses: List<CourseEntity>,
        field: SortField,
        algorithm: SortAlgorithm
    ): SortBenchmarkResult {
        return when (algorithm) {
            SortAlgorithm.QUICK_SORT -> quickSort(courses, field)
            SortAlgorithm.MERGE_SORT -> mergeSort(courses, field)
        }
    }

    /**
     * Quick Sort O(n log n) average using Lomuto partition on a MutableList.
     */
    fun quickSort(courses: List<CourseEntity>, field: SortField): SortBenchmarkResult {
        val list = courses.toMutableList()
        var comparisons = 0
        var swaps = 0

        fun swap(i: Int, j: Int) {
            if (i != j) {
                val tmp = list[i]
                list[i] = list[j]
                list[j] = tmp
                swaps++
            }
        }

        fun partition(low: Int, high: Int): Int {
            val pivot = list[high]
            var i = low - 1
            for (j in low until high) {
                comparisons++
                if (compareCourses(list[j], pivot, field) <= 0) {
                    i++
                    swap(i, j)
                }
            }
            swap(i + 1, high)
            return i + 1
        }

        fun sortRange(low: Int, high: Int) {
            if (low < high) {
                val p = partition(low, high)
                sortRange(low, p - 1)
                sortRange(p + 1, high)
            }
        }

        if (list.size > 1) {
            sortRange(0, list.lastIndex)
        }

        return SortBenchmarkResult(
            algorithmName = "Quick Sort",
            sortedCourses = list,
            comparisons = comparisons,
            operations = swaps
        )
    }

    /**
     * Merge Sort O(n log n) guaranteed stable sort.
     */
    fun mergeSort(courses: List<CourseEntity>, field: SortField): SortBenchmarkResult {
        var comparisons = 0
        var merges = 0

        fun merge(left: List<CourseEntity>, right: List<CourseEntity>): List<CourseEntity> {
            val result = ArrayList<CourseEntity>(left.size + right.size)
            var i = 0
            var j = 0
            while (i < left.size && j < right.size) {
                comparisons++
                if (compareCourses(left[i], right[j], field) <= 0) {
                    result.add(left[i])
                    i++
                } else {
                    result.add(right[j])
                    j++
                }
                merges++
            }
            while (i < left.size) {
                result.add(left[i])
                i++
                merges++
            }
            while (j < right.size) {
                result.add(right[j])
                j++
                merges++
            }
            return result
        }

        fun divideAndConquer(items: List<CourseEntity>): List<CourseEntity> {
            if (items.size <= 1) return items
            val mid = items.size / 2
            val left = divideAndConquer(items.subList(0, mid))
            val right = divideAndConquer(items.subList(mid, items.size))
            return merge(left, right)
        }

        val sorted = divideAndConquer(courses)
        return SortBenchmarkResult(
            algorithmName = "Merge Sort",
            sortedCourses = sorted,
            comparisons = comparisons,
            operations = merges
        )
    }

    private fun compareCourses(a: CourseEntity, b: CourseEntity, field: SortField): Int {
        return when (field) {
            SortField.FEATURED -> {
                val featCmp = b.isFeatured.compareTo(a.isFeatured)
                if (featCmp != 0) featCmp else a.code.compareTo(b.code, ignoreCase = true)
            }
            SortField.TITLE_ASC -> a.title.compareTo(b.title, ignoreCase = true)
            SortField.FEE_LOW_HIGH -> a.fee.compareTo(b.fee)
            SortField.FEE_HIGH_LOW -> b.fee.compareTo(a.fee)
            SortField.SEATS_AVAILABLE -> b.availableSeats.compareTo(a.availableSeats)
            SortField.CODE_ASC -> a.code.compareTo(b.code, ignoreCase = true)
        }
    }
}
