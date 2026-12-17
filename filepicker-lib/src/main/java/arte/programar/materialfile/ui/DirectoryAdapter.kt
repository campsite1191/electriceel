package arte.programar.materialfile.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import arte.programar.materialfile.R
import arte.programar.materialfile.utils.FileTypeUtils

internal class DirectoryAdapter(
    private val mFiles: List<File>
) : RecyclerView.Adapter<DirectoryAdapter.DirectoryViewHolder>() {

    private var mOnItemClickListener: OnItemClickListener? = null

    fun setOnItemClickListener(listener: OnItemClickListener?) {
        mOnItemClickListener = listener
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DirectoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_file, parent, false)

        return DirectoryViewHolder(view, mOnItemClickListener)
    }

    override fun onBindViewHolder(holder: DirectoryViewHolder, position: Int) {
        val currentFile = mFiles[position]

        val fileType = FileTypeUtils.getFileType(currentFile)
        holder.mFileImage.setImageResource(fileType.icon)
        holder.mFileSubtitle.setText(fileType.description)
        holder.mFileTitle.text = currentFile.name
    }

    override fun getItemCount(): Int = mFiles.size

    fun getModel(index: Int): File = mFiles[index]

    internal class DirectoryViewHolder(
        itemView: View,
        clickListener: OnItemClickListener?
    ) : RecyclerView.ViewHolder(itemView) {

        internal val mFileImage: ImageView =
            itemView.findViewById(R.id.item_file_image)
        internal val mFileTitle: TextView =
            itemView.findViewById(R.id.item_file_title)
        internal val mFileSubtitle: TextView =
            itemView.findViewById(R.id.item_file_subtitle)

        init {
            itemView.setOnClickListener { v ->
                // MOD:
                //clickListener.onItemClick(v, getBindingAdapterPosition());
                clickListener?.onItemClick(v, adapterPosition)
            }
        }
    }
}
