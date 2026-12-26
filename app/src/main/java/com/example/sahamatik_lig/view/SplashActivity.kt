package com.example.sahamatik_lig.view

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.app.AppCompatActivity
import com.example.sahamatik_lig.databinding.ActivitySplashBinding

/**
 * Uygulama açılış (Splash) ekranı.
 *
 * Mimari Kural (GEMINI.md):
 * - Kullanıcıyı gereksiz 3 saniyelik dönen animasyonlarla bekletmez;
 *   kısa ve akıcı marka geçişinin ardından doğrudan [MainActivity] ekranına yönlendirir.
 */
class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding
    private val gecisHandler = Handler(Looper.getMainLooper())
    private val gecisGorevi = Runnable {
        if (!isFinishing && !isDestroyed) {
            startActivity(Intent(this@SplashActivity, MainActivity::class.java))
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Marka amblemi ve başlığı için sade, hızlı giriş animasyonu
        binding.layoutSplashMerkez.alpha = 0f
        binding.layoutSplashMerkez.scaleX = 0.92f
        binding.layoutSplashMerkez.scaleY = 0.92f
        binding.layoutSplashMerkez.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(500L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        gecisHandler.postDelayed(gecisGorevi, 1150L)
    }

    override fun onDestroy() {
        gecisHandler.removeCallbacks(gecisGorevi)
        super.onDestroy()
    }
}
