package com.example.watchbook.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.button.MaterialButton
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.watchbook.MainActivity
import com.example.watchbook.R
import com.example.watchbook.databinding.FragmentSettingsBinding
import com.example.watchbook.ui.settings.ThemeManager.ThemeMode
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

        setupThemeButtons()
	}

    private fun setupThemeButtons() {
        val buttons: List<MaterialButton> = listOf(
            binding.systemButton,
            binding.lightButton,
            binding.darkButton
        )

        fun updateChecked(selectedIndex: Int) {
            buttons.forEachIndexed { index, button ->
                button.isChecked = index == selectedIndex
            }
        }

        // Initialize according to saved theme
        when (ThemeManager.loadThemeMode(requireContext())) {
            ThemeMode.SYSTEM -> updateChecked(0)
            ThemeMode.LIGHT -> updateChecked(1)
            ThemeMode.DARK -> updateChecked(2)
        }

        binding.systemButton.setOnClickListener {
            updateChecked(0)
            ThemeManager.setTheme(requireContext(), ThemeMode.SYSTEM)
        }
        binding.lightButton.setOnClickListener {
            updateChecked(1)
            ThemeManager.setTheme(requireContext(), ThemeMode.LIGHT)
        }
        binding.darkButton.setOnClickListener {
            updateChecked(2)
            ThemeManager.setTheme(requireContext(), ThemeMode.DARK)
        }
    }

	override fun onDestroyView() {
		super.onDestroyView()
		_binding = null
	}
}





