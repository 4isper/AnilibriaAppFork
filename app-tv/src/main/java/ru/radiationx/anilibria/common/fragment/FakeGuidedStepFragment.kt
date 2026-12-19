package ru.radiationx.anilibria.common.fragment

import android.os.Bundle
import androidx.fragment.app.FragmentTransaction
import androidx.leanback.app.GuidedStepSupportFragment
import org.koin.core.context.GlobalContext
import ru.radiationx.shared.ktx.android.attachBackPressed

open class FakeGuidedStepFragment : GuidedStepSupportFragment() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        attachBackPressed {
            if (isEnabled) {
                GlobalContext.get().get<GuidedRouter>().exit()
                isEnabled = false
            }
        }
    }

    fun fakeOnAddSharedElementTransition(
        transaction: FragmentTransaction,
        disappearingFragment: GuidedStepSupportFragment
    ) {
        onAddSharedElementTransition(transaction, disappearingFragment)
    }
}