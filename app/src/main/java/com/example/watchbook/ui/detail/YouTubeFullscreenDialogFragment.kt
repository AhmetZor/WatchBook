package com.example.watchbook.ui.detail

import android.os.Bundle
import android.content.pm.ActivityInfo
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.example.watchbook.databinding.DialogYoutubeFullscreenBinding
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.utils.YouTubePlayerTracker

class YouTubeFullscreenDialogFragment : DialogFragment() {

    private var _binding: DialogYoutubeFullscreenBinding? = null
    private val binding get() = _binding!!
    private val tracker = YouTubePlayerTracker()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogYoutubeFullscreenBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Force landscape and hide system bars for true fullscreen
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        hideSystemBars()
        val videoId = requireArguments().getString(ARG_VIDEO_ID) ?: return
        val startSeconds = requireArguments().getFloat(ARG_START_SECONDS, 0f)

        lifecycle.addObserver(binding.youtubePlayerView)
        binding.youtubePlayerView.addYouTubePlayerListener(object : AbstractYouTubePlayerListener() {
            override fun onReady(youTubePlayer: YouTubePlayer) {
                youTubePlayer.addListener(tracker)
                youTubePlayer.loadVideo(videoId, startSeconds)
            }
        })

        binding.closeButton.setOnClickListener { dismiss() }
    }

    override fun onDestroyView() {
        // Restore portrait and system bars
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        showSystemBars()
        parentFragmentManager.setFragmentResult(
            RESULT_KEY,
            bundleOf("lastSecond" to tracker.currentSecond)
        )
        _binding?.youtubePlayerView?.release()
        _binding = null
        super.onDestroyView()
    }

    private fun hideSystemBars() {
        val window = requireActivity().window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, requireView()).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun showSystemBars() {
        val window = requireActivity().window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, requireView()).show(WindowInsetsCompat.Type.systemBars())
    }

    companion object {
        private const val ARG_VIDEO_ID = "video_id"
        private const val ARG_START_SECONDS = "start"
        const val RESULT_KEY = "yt_fullscreen_result"

        fun newInstance(videoId: String, startSeconds: Float): YouTubeFullscreenDialogFragment {
            return YouTubeFullscreenDialogFragment().apply {
                arguments = bundleOf(
                    ARG_VIDEO_ID to videoId,
                    ARG_START_SECONDS to startSeconds
                )
            }
        }
    }
}



