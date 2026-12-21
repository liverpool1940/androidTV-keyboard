package com.example.tvkeyboard;

import android.view.View;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.lifecycle.ViewModelStore;
import androidx.lifecycle.ViewModelStoreOwner;
import androidx.lifecycle.ViewTreeLifecycleOwner;
import androidx.lifecycle.ViewTreeViewModelStoreOwner;
import androidx.savedstate.SavedStateRegistry;
import androidx.savedstate.SavedStateRegistryController;
import androidx.savedstate.SavedStateRegistryOwner;
import androidx.savedstate.ViewTreeSavedStateRegistryOwner;

/**
 * Jetpack Compose needs a lifecycle, a ViewModelStore and a SavedStateRegistry attached to the view tree.
 * Activities provide them; an InputMethodService does not, so this class stands in for one.
 *
 * It is written in Java on purpose: the interfaces and the ViewTree*Owner helpers changed between Java and
 * Kotlin across AndroidX releases, and the Java call signatures are the same in all of them.
 */
public final class ImeLifecycleHost implements LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private final LifecycleRegistry lifecycleRegistry = new LifecycleRegistry(this);
    private final ViewModelStore viewModelStore = new ViewModelStore();
    private final SavedStateRegistryController savedStateController = SavedStateRegistryController.create(this);

    /** Call from Service.onCreate(). Moves the lifecycle straight to RESUMED so Compose recomposes. */
    public void create() {
        savedStateController.performAttach();
        savedStateController.performRestore(null);
        lifecycleRegistry.setCurrentState(Lifecycle.State.RESUMED);
    }

    /** Call from Service.onDestroy(). */
    public void destroy() {
        lifecycleRegistry.setCurrentState(Lifecycle.State.DESTROYED);
        viewModelStore.clear();
    }

    /** Tag a view (the window's decor view, and the ComposeView) so Compose can find the owners above it. */
    public void install(View view) {
        ViewTreeLifecycleOwner.set(view, this);
        ViewTreeViewModelStoreOwner.set(view, this);
        ViewTreeSavedStateRegistryOwner.set(view, this);
    }

    @Override
    public Lifecycle getLifecycle() {
        return lifecycleRegistry;
    }

    @Override
    public ViewModelStore getViewModelStore() {
        return viewModelStore;
    }

    @Override
    public SavedStateRegistry getSavedStateRegistry() {
        return savedStateController.getSavedStateRegistry();
    }
}
