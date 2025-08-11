package com.example.watchbook.ui.home

import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.watchbook.domain.model.MovieCategory

class CategoryPagerFragmentAdapter(
    fragment: Fragment,
    private val categories: List<MovieCategory>
) : FragmentStateAdapter(fragment) {

    override fun getItemCount(): Int = categories.size

    override fun createFragment(position: Int): Fragment {
        val category = categories[position]
        return CategoryPageFragment.newInstance(category)
    }
}








