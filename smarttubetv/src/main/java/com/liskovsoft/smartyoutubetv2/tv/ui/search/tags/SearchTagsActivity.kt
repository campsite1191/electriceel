package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags

import android.os.Bundle
import android.view.KeyEvent
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity

class SearchTagsActivity : LeanbackActivity() {
    private lateinit var fragment: SearchTagsFragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.fragment_search_tags)
        fragment = supportFragmentManager.findFragmentById(R.id.search_tags_fragment) as SearchTagsFragment
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // If there are no results found, press the left key to reselect the microphone
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT && !fragment.hasResults()) {
            fragment.focusOnSearchField()
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun finishReally() {
        super.finishReally()

        fragment.onFinish()
    }
}
