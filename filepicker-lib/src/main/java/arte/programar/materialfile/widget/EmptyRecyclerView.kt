package arte.programar.materialfile.widget

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.recyclerview.widget.RecyclerView

open class EmptyRecyclerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : RecyclerView(context, attrs, defStyle) {

    @Nullable
    private var mEmptyView: View? = null

    @NonNull
    private val observer = object : AdapterDataObserver() {
        override fun onChanged() {
            super.onChanged()
            checkIfEmpty()
        }
    }

    fun checkIfEmpty() {
        val adapter = getAdapter()

        if (mEmptyView != null && adapter != null) {
            mEmptyView?.visibility = if (adapter.itemCount > 0) GONE else VISIBLE
        }
    }

    override fun setAdapter(adapter: RecyclerView.Adapter<*>?) {
        val oldAdapter = getAdapter()
        if (oldAdapter != null) {
            oldAdapter.unregisterAdapterDataObserver(observer)
        }
        super.setAdapter(adapter)
        if (adapter != null) {
            adapter.registerAdapterDataObserver(observer)
        }
    }

    fun setEmptyView(mEmptyView: View?) {
        this.mEmptyView = mEmptyView
        checkIfEmpty()
    }
}
