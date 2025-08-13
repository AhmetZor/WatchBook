package com.example.watchbook.ui.stampbook

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.watchbook.domain.model.WatchState
import com.example.watchbook.databinding.FragmentStampbookBinding
import com.example.watchbook.ui.home.HomeViewModel
import com.google.android.material.tabs.TabLayoutMediator
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber
import com.example.watchbook.R
import com.example.watchbook.MainActivity

@AndroidEntryPoint
class StampbookFragment : Fragment() {

    private var _binding: FragmentStampbookBinding? = null
    private val binding get() = _binding!!
    
    private val homeViewModel: HomeViewModel by activityViewModels()
    private lateinit var stampbookPagerAdapter: StampbookPagerAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentStampbookBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Toolbar: title WatchBook, back button
        (requireActivity() as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.apply {
            title = "WatchBook"
            setDisplayHomeAsUpEnabled(true)
        }
        val toolbar = (requireActivity() as MainActivity).getToolbar()
        val backIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(requireContext(), R.drawable.ic_arrow_left)
        if (toolbar.navigationIcon !== backIcon) {
            toolbar.setNavigationIcon(R.drawable.ic_arrow_left)
        }
        toolbar.setNavigationOnClickListener { requireActivity().onBackPressedDispatcher.onBackPressed() }

        setupViewPager()
        setupTabLayout()
        observeCollectionState()
    }
    
    private fun setupViewPager() {
        stampbookPagerAdapter = StampbookPagerAdapter(this)
        binding.viewPager.adapter = stampbookPagerAdapter
    }
    
    private fun setupTabLayout() {
        TabLayoutMediator(binding.tabLayout, binding.viewPager) { tab, position ->
            tab.text = when (position) {
                0 -> "Favourite"
                1 -> "Watched"
                2 -> "Will Watch"
                3 -> "Not Interested"
                else -> "Unknown"
            }
        }.attach()
    }
    
    private fun observeCollectionState() {
        viewLifecycleOwner.lifecycleScope.launch {
            homeViewModel.allMarkedMovieIds.collectLatest { allMarkedIds ->
                if (allMarkedIds.isEmpty()) {
                    binding.emptyState.visibility = View.VISIBLE
                    binding.viewPager.visibility = View.GONE
                    binding.tabLayout.visibility = View.GONE
                } else {
                    binding.emptyState.visibility = View.GONE
                    binding.viewPager.visibility = View.VISIBLE
                    binding.tabLayout.visibility = View.VISIBLE
                }
            }
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
    
    inner class StampbookPagerAdapter(fragment: Fragment) : FragmentStateAdapter(fragment) {
        override fun getItemCount(): Int = 4
        
        override fun createFragment(position: Int): Fragment {
            return when (position) {
                0 -> WatchStateCollectionFragment.newInstance(WatchState.FAVOURITE)
                1 -> WatchStateCollectionFragment.newInstance(WatchState.WATCHED)
                2 -> WatchStateCollectionFragment.newInstance(WatchState.WILL_WATCH)
                3 -> WatchStateCollectionFragment.newInstance(WatchState.NOT_INTERESTED)
                else -> throw IllegalArgumentException("Invalid position: $position")
            }
        }
    }
}