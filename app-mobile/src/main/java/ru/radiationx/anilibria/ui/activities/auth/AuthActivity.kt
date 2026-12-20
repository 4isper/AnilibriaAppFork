package ru.radiationx.anilibria.ui.activities.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.updatePadding
import com.github.terrakok.cicerone.NavigatorHolder
import com.github.terrakok.cicerone.Router
import com.github.terrakok.cicerone.androidx.AppNavigator
import org.koin.android.ext.android.inject
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.navigation.BaseFragmentScreen
import ru.radiationx.anilibria.navigation.Screens
import ru.radiationx.anilibria.ui.activities.BaseActivity
import ru.radiationx.anilibria.ui.common.BackButtonListener
import ru.radiationx.shared.ktx.android.getExtra

/**
 * Created by radiationx on 30.12.17.
 */
class AuthActivity : BaseActivity() {

    companion object {
        private const val ARG_INIT_SCREEN = "arg_screen"

        fun newIntent(context: Context, rootScreen: BaseFragmentScreen? = null): Intent =
            Intent(context, AuthActivity::class.java).apply {
                putExtra(ARG_INIT_SCREEN, rootScreen)
            }
    }

    private val router by inject<Router>()

    private val navigationHolder by inject<NavigatorHolder>()

    private val navigatorNew by lazy {
        object : AppNavigator(this, R.id.root_container) {

        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.DayNightAppTheme_NoActionBar)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply {
            val value = TypedValue()
            if (theme.resolveAttribute(
                    com.google.android.material.R.attr.colorSurface,
                    value,
                    true
                )
            ) {
                setBackgroundColor(value.data)
            }
        }
        val container = FrameLayout(this).apply {
            id = R.id.root_container
        }
        root.addView(
            container,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val contentInsets = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
                    .or(WindowInsetsCompat.Type.displayCutout())
                    .or(WindowInsetsCompat.Type.ime())
            )
            container.updatePadding(
                top = contentInsets.top,
                left = contentInsets.left,
                right = contentInsets.right,
                bottom = contentInsets.bottom
            )
            insets
        }

        root.doOnAttach {
            it.requestApplyInsets()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val fragment = supportFragmentManager.findFragmentById(R.id.root_container)
                val fragmentBackHandled = (fragment as? BackButtonListener)?.onBackPressed() ?: false
                val canPopScreen = supportFragmentManager.backStackEntryCount >= 1
                when {
                    fragmentBackHandled -> Unit
                    canPopScreen -> router.exit()
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })

        if (savedInstanceState == null) {
            val initScreen = getExtra<BaseFragmentScreen>(ARG_INIT_SCREEN) ?: Screens.AuthMain()
            router.newRootScreen(initScreen)
        }
    }

    override fun onResumeFragments() {
        super.onResumeFragments()
        navigationHolder.setNavigator(navigatorNew)
    }

    override fun onPause() {
        super.onPause()
        navigationHolder.removeNavigator()
    }
}
