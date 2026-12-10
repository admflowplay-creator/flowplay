package com.nexusflow.flowplay.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.nexusflow.flowplay.core.ui.FlowViewModel

class TvActivity : ComponentActivity() {

    /** Escopo de Activity: o mesmo ViewModel (e o mesmo player) serve todas as telas. */
    private val vm: FlowViewModel by viewModels { FlowViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TvApp(vm) }
    }

    override fun onStop() {
        super.onStop()
        vm.onAppBackgrounded() // pausa técnica: não mostra anúncio
    }
}
