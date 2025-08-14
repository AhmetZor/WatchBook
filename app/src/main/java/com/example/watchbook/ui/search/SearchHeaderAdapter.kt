package com.example.watchbook.ui.search

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.watchbook.databinding.ItemSearchHeaderBinding
import com.example.watchbook.databinding.LayoutSearchFiltersBinding
import com.example.watchbook.databinding.LayoutSortPanelBinding
import com.example.watchbook.domain.model.*
import com.google.android.material.chip.Chip

class SearchHeaderAdapter(
    private val callbacks: Callbacks
) : RecyclerView.Adapter<SearchHeaderAdapter.HeaderViewHolder>() {

    interface Callbacks {
        fun onApplySort(sorting: SearchSorting)
        fun onResetSort()

        fun onYearRangeChanged(range: IntRange?)
        fun onLengthRangeChanged(range: IntRange?)
        fun onApplyFilters()
        fun onResetFilters()

        fun onAddGenre()
        fun onAddProvider()
        fun onAddCountry()
        fun onAddMovieStatus()

        fun onRemoveGenre(id: Int)
        fun onRemoveProvider(id: Int)
        fun onRemoveCountry(code: String)
        fun onRemoveMovieStatus(status: WatchState)
    }

    private var isSortVisible: Boolean = false
    private var isFilterVisible: Boolean = false

    // Keep reference to the single bound header so we can update UI without rebinding
    private var boundHolder: HeaderViewHolder? = null

    // Latest data for rendering
    private var latestFilters: SearchFilters = SearchFilters()
    private var availableGenres: List<Genre> = emptyList()
    private var availableProvidersCount: Int = 0
    private var availableGenresCount: Int = 0
    private var availableCountriesCount: Int = Country.getPopularCountries().size
    private var availableStatusesCount: Int = WatchState.entries.count { it != WatchState.NONE }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HeaderViewHolder {
        val binding = ItemSearchHeaderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return HeaderViewHolder(binding)
    }

    override fun getItemCount(): Int = 1

    override fun onBindViewHolder(holder: HeaderViewHolder, position: Int) {
        boundHolder = holder
        holder.bind(isSortVisible, isFilterVisible, callbacks)
        holder.renderFilters(
            latestFilters,
            availableGenres,
            availableProvidersCount,
            availableGenresCount,
            availableCountriesCount,
            availableStatusesCount
        )
    }

    override fun onViewRecycled(holder: HeaderViewHolder) {
        super.onViewRecycled(holder)
        if (boundHolder === holder) {
            boundHolder = null
        }
    }

    fun setSortVisible(visible: Boolean) {
        isSortVisible = visible
        boundHolder?.let { holder ->
            // Update visibility directly to avoid rebinding that interrupts text input
            holder.itemView.findViewById<View>(com.example.watchbook.R.id.sortPanelCard)?.visibility = if (visible) View.VISIBLE else View.GONE
        } ?: run {
            notifyItemChanged(0)
        }
    }

    fun setFilterVisible(visible: Boolean) {
        isFilterVisible = visible
        boundHolder?.let { holder ->
            holder.itemView.findViewById<View>(com.example.watchbook.R.id.filterPanelCard)?.visibility = if (visible) View.VISIBLE else View.GONE
        } ?: run {
            notifyItemChanged(0)
        }
    }

    fun updateAvailableGenres(genres: List<Genre>) {
        availableGenres = genres
        availableGenresCount = genres.size
        boundHolder?.renderFilters(
            latestFilters,
            availableGenres,
            availableProvidersCount,
            availableGenresCount,
            availableCountriesCount,
            availableStatusesCount
        ) ?: notifyItemChanged(0)
    }

    fun updateAvailableCounts(providersCount: Int, statusesCount: Int, countriesCount: Int) {
        availableProvidersCount = providersCount
        availableStatusesCount = statusesCount
        availableCountriesCount = countriesCount
        boundHolder?.renderFilters(
            latestFilters,
            availableGenres,
            availableProvidersCount,
            availableGenresCount,
            availableCountriesCount,
            availableStatusesCount
        ) ?: notifyItemChanged(0)
    }

    fun renderFilters(filters: SearchFilters) {
        latestFilters = filters
        // Update the currently bound header directly to avoid losing focus in text fields
        boundHolder?.renderFilters(
            latestFilters,
            availableGenres,
            availableProvidersCount,
            availableGenresCount,
            availableCountriesCount,
            availableStatusesCount
        ) ?: notifyItemChanged(0)
    }

    class HeaderViewHolder(
        private val binding: ItemSearchHeaderBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private lateinit var callbacks: Callbacks

        private val sortBinding: LayoutSortPanelBinding by lazy {
            LayoutSortPanelBinding.bind(binding.sortPanelCard.getChildAt(0))
        }
        private val filterBinding: LayoutSearchFiltersBinding by lazy {
            LayoutSearchFiltersBinding.bind(binding.filterPanelCard.getChildAt(0))
        }

        fun bind(
            sortVisible: Boolean,
            filterVisible: Boolean,
            callbacks: Callbacks,
        ) {
            this.callbacks = callbacks
            binding.sortPanelCard.visibility = if (sortVisible) View.VISIBLE else View.GONE
            binding.filterPanelCard.visibility = if (filterVisible) View.VISIBLE else View.GONE

            setupSortPanel(callbacks)
            setupFilterPanel(callbacks)
        }

        private fun setupSortPanel(callbacks: Callbacks) {
            val orderButtons = listOf(sortBinding.descendingButton, sortBinding.ascendingButton)
            val criteriaButtons = listOf(
                sortBinding.releaseDateButton,
                sortBinding.lengthButton,
                sortBinding.popularityButton,
                sortBinding.revenueButton
            )

            sortBinding.descendingButton.setOnClickListener { updateOrderSelection(orderButtons, sortBinding.descendingButton) }
            sortBinding.ascendingButton.setOnClickListener { updateOrderSelection(orderButtons, sortBinding.ascendingButton) }

            sortBinding.releaseDateButton.setOnClickListener { updateCriteriaSelection(criteriaButtons, sortBinding.releaseDateButton) }
            sortBinding.lengthButton.setOnClickListener { updateCriteriaSelection(criteriaButtons, sortBinding.lengthButton) }
            sortBinding.popularityButton.setOnClickListener { updateCriteriaSelection(criteriaButtons, sortBinding.popularityButton) }
            sortBinding.revenueButton.setOnClickListener { updateCriteriaSelection(criteriaButtons, sortBinding.revenueButton) }

            sortBinding.applySortButton.setOnClickListener {
                val selectedOrder = if (sortBinding.descendingButton.isChecked) SortOrder.DESCENDING else SortOrder.ASCENDING
                val selectedCriteria = when {
                    sortBinding.releaseDateButton.isChecked -> SortCriteria.RELEASE_DATE
                    sortBinding.lengthButton.isChecked -> SortCriteria.LENGTH
                    sortBinding.popularityButton.isChecked -> SortCriteria.POPULARITY
                    sortBinding.revenueButton.isChecked -> SortCriteria.REVENUE
                    else -> SortCriteria.POPULARITY
                }
                callbacks.onApplySort(SearchSorting(selectedCriteria, selectedOrder))
            }

            sortBinding.resetSortButton.setOnClickListener {
                callbacks.onResetSort()
                orderButtons.forEach { it.isChecked = false }
                criteriaButtons.forEach { it.isChecked = false }
                sortBinding.descendingButton.isChecked = true
                sortBinding.popularityButton.isChecked = true
            }
        }

        private fun setupFilterPanel(callbacks: Callbacks) {
            // Do NOT push updates to ViewModel on every keystroke; apply only when user taps Apply
            filterBinding.applyFiltersButton.setOnClickListener {
                callbacks.onYearRangeChanged(parseYearRange())
                callbacks.onLengthRangeChanged(parseLengthRange())
                callbacks.onApplyFilters()
            }
            filterBinding.resetFiltersButton.setOnClickListener {
                // Clear inputs locally to reflect reset immediately
                if (filterBinding.minYearInput.text?.isNotEmpty() == true) filterBinding.minYearInput.setText("")
                if (filterBinding.maxYearInput.text?.isNotEmpty() == true) filterBinding.maxYearInput.setText("")
                if (filterBinding.minLengthInput.text?.isNotEmpty() == true) filterBinding.minLengthInput.setText("")
                if (filterBinding.maxLengthInput.text?.isNotEmpty() == true) filterBinding.maxLengthInput.setText("")
                // Explicitly clear ranges as part of reset
                callbacks.onYearRangeChanged(null)
                callbacks.onLengthRangeChanged(null)
                callbacks.onResetFilters()
            }

            filterBinding.addGenreButton.setOnClickListener { callbacks.onAddGenre() }
            filterBinding.addStreamingProviderButton.setOnClickListener { callbacks.onAddProvider() }
            filterBinding.addCountryButton.setOnClickListener { callbacks.onAddCountry() }
            filterBinding.addMovieStatusButton.setOnClickListener { callbacks.onAddMovieStatus() }
        }

        private fun parseYearRange(): IntRange? {
            val minYear = filterBinding.minYearInput.text.toString().toIntOrNull()
            val maxYear = filterBinding.maxYearInput.text.toString().toIntOrNull()
            return when {
                minYear != null && maxYear != null -> minYear..maxYear
                minYear != null -> minYear..2030
                maxYear != null -> 1900..maxYear
                else -> null
            }
        }

        private fun parseLengthRange(): IntRange? {
            val minLen = filterBinding.minLengthInput.text.toString().toIntOrNull()
            val maxLen = filterBinding.maxLengthInput.text.toString().toIntOrNull()
            return when {
                minLen != null && maxLen != null -> minLen..maxLen
                minLen != null -> minLen..500
                maxLen != null -> 0..maxLen
                else -> null
            }
        }

        fun renderFilters(
            filters: SearchFilters,
            availableGenres: List<Genre>,
            availableProvidersCount: Int,
            availableGenresCount: Int,
            availableCountriesCount: Int,
            availableStatusesCount: Int
        ) {
            // Sync year inputs with filters
            val yearRange = filters.yearRange
            if (yearRange != null) {
                val minText = yearRange.first.toString()
                val maxText = yearRange.last.toString()
                if (filterBinding.minYearInput.text?.toString() != minText) {
                    filterBinding.minYearInput.setText(minText)
                }
                if (filterBinding.maxYearInput.text?.toString() != maxText) {
                    filterBinding.maxYearInput.setText(maxText)
                }
            } else {
                if (!filterBinding.minYearInput.text.isNullOrEmpty()) filterBinding.minYearInput.setText("")
                if (!filterBinding.maxYearInput.text.isNullOrEmpty()) filterBinding.maxYearInput.setText("")
            }

            // Sync length inputs with filters
            val lengthRange = filters.lengthRange
            if (lengthRange != null) {
                val minLenText = lengthRange.first.toString()
                val maxLenText = lengthRange.last.toString()
                if (filterBinding.minLengthInput.text?.toString() != minLenText) {
                    filterBinding.minLengthInput.setText(minLenText)
                }
                if (filterBinding.maxLengthInput.text?.toString() != maxLenText) {
                    filterBinding.maxLengthInput.setText(maxLenText)
                }
            } else {
                if (!filterBinding.minLengthInput.text.isNullOrEmpty()) filterBinding.minLengthInput.setText("")
                if (!filterBinding.maxLengthInput.text.isNullOrEmpty()) filterBinding.maxLengthInput.setText("")
            }

            // Genres
            val selectedGenres = availableGenres.filter { filters.genres.contains(it.id) }
            renderGenreChips(selectedGenres)

            // Providers
            renderProviderChips(filters.streamingProviders)

            // Countries
            renderCountryChips(filters.countries)

            // Watch states
            renderStatusChips(filters.selectedWatchStates)

            // Add button visibility
            if (availableProvidersCount > 0) {
                filterBinding.streamingProviderAddContainer.visibility = if (filters.streamingProviders.size >= availableProvidersCount) View.GONE else View.VISIBLE
            } else {
                filterBinding.streamingProviderAddContainer.visibility = View.VISIBLE
            }

            if (availableGenresCount > 0) {
                filterBinding.genreAddContainer.visibility = if (filters.genres.size >= availableGenresCount) View.GONE else View.VISIBLE
            } else {
                filterBinding.genreAddContainer.visibility = View.VISIBLE
            }

            filterBinding.countryAddContainer.visibility = if (filters.countries.size >= availableCountriesCount) View.GONE else View.VISIBLE
            filterBinding.movieStatusAddContainer.visibility = if (filters.selectedWatchStates.size >= availableStatusesCount) View.GONE else View.VISIBLE
        }

        private fun renderGenreChips(genres: List<Genre>) {
            filterBinding.genresChipGroup.removeAllViews()
            genres.forEach { genre ->
                val chip = createRemovableChip(genre.name) {
                    callbacks.onRemoveGenre(genre.id)
                }
                filterBinding.genresChipGroup.addView(chip)
            }
        }

        private fun renderProviderChips(providers: List<StreamingProvider>) {
            filterBinding.streamingProvidersChipGroup.removeAllViews()
            providers.forEach { provider ->
                val chip = createRemovableChip(provider.name) {
                    callbacks.onRemoveProvider(provider.id)
                }
                filterBinding.streamingProvidersChipGroup.addView(chip)
            }
        }

        private fun renderCountryChips(countries: List<Country>) {
            filterBinding.countriesChipGroup.removeAllViews()
            countries.forEach { country ->
                val chip = createRemovableChip("${country.name} (${country.code})") {
                    callbacks.onRemoveCountry(country.code)
                }
                filterBinding.countriesChipGroup.addView(chip)
            }
        }

        private fun renderStatusChips(statuses: Set<WatchState>) {
            filterBinding.movieStatusChipGroup.removeAllViews()
            statuses.forEach { status ->
                val chip = createRemovableChip(com.example.watchbook.ui.common.WatchStateUi.label(binding.root.context, status)) {
                    callbacks.onRemoveMovieStatus(status)
                }
                filterBinding.movieStatusChipGroup.addView(chip)
            }
        }


        private fun createRemovableChip(text: String, onRemove: () -> Unit): Chip {
            val chip = Chip(binding.root.context)
            chip.text = text
            chip.isCloseIconVisible = true
            chip.setOnCloseIconClickListener { onRemove() }
            return chip
        }

        private fun updateOrderSelection(buttons: List<com.google.android.material.button.MaterialButton>, selectedButton: com.google.android.material.button.MaterialButton) {
            buttons.forEach { it.isChecked = it == selectedButton }
        }

        private fun updateCriteriaSelection(buttons: List<com.google.android.material.button.MaterialButton>, selectedButton: com.google.android.material.button.MaterialButton) {
            buttons.forEach { it.isChecked = it == selectedButton }
        }
    }
}


