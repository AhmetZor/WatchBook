package com.example.watchbook.ui.home

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.example.watchbook.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home) {

    private val vm: HomeViewModel by viewModels()
    private lateinit var adapter: MovieStampAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = MovieStampAdapter { movie ->
            // TODO navigate to Detail later
        }

        val recycler = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recycler)
        recycler.layoutManager = GridLayoutManager(requireContext(), 4)
        recycler.adapter = adapter

        // Collect PagingData
        viewLifecycleOwner.lifecycleScope.launch {
            vm.popularFlow.collectLatest(adapter::submitData)
        }
    }
}
