package br.org.bussolaacessivel.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.org.bussolaacessivel.AppContainer

/** Fábrica simples de ViewModels com acesso ao contêiner de dependências. */
inline fun <reified VM : ViewModel> containerViewModelFactory(
    container: AppContainer,
    crossinline create: (AppContainer) -> VM
): ViewModelProvider.Factory = viewModelFactory {
    initializer { create(container) }
}
