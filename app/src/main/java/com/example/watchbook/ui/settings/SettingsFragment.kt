package com.example.watchbook.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.watchbook.MainActivity
import com.example.watchbook.R
import com.example.watchbook.databinding.FragmentSettingsBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingsFragment : Fragment() {

	private var _binding: FragmentSettingsBinding? = null
	private val binding get() = _binding!!

	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?
	): View {
		_binding = FragmentSettingsBinding.inflate(inflater, container, false)
		return binding.root
	}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
		super.onViewCreated(view, savedInstanceState)
		// Configure toolbar for Settings: show back arrow and proper title
		(requireActivity() as? AppCompatActivity)?.supportActionBar?.apply {
			title = "Settings"
			setDisplayHomeAsUpEnabled(true)
		}
		val toolbar = (requireActivity() as MainActivity).getToolbar()
		toolbar.navigationIcon = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_arrow_left)
		toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
	}

	override fun onDestroyView() {
		super.onDestroyView()
		_binding = null
	}
}





