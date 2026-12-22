package com.campsite1191.cove.presenter.service;

import com.campsite1191.cove.di.AppPrefsEntryPoint;

import com.campsite1191.cove.config.prefs.AppPrefs;

import org.robolectric.RuntimeEnvironment;

/**
 * For the tests of other packages that make the sidebar (e.g. by building the settings panels): drops its listener when they're
 * done, so it doesn't write its sidebar into the profiles of the tests run after them (see SidebarService.restoreState)
 */
public final class SidebarServiceTesting {
    private SidebarServiceTesting() {
    }

    public static void reset() {
        AppPrefsEntryPoint.from(RuntimeEnvironment.getApplication()).removeListenersOfType(SidebarService.class);
    }
}
