package arte.programar.materialfile.ui

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import java.io.File
import arte.programar.materialfile.R
import arte.programar.materialfile.filter.FileFilter
import arte.programar.materialfile.utils.FileUtils
import arte.programar.materialfile.widget.EmptyRecyclerView

open class DirectoryFragment : Fragment() {

    private var mEmptyView: View? = null
    private var mFile: File? = null

    private var mFilter: FileFilter? = null

    private lateinit var mDirectoryRecyclerView: EmptyRecyclerView
    private lateinit var mDirectoryAdapter: DirectoryAdapter
    private var mFileClickListener: FileClickListener? = null

    @Nullable
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_directory, container, false)

        mDirectoryRecyclerView = view.findViewById(R.id.directory_recycler_view)
        mEmptyView = view.findViewById(R.id.directory_empty_view)

        return view
    }

    override fun onViewCreated(@NonNull view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initArgs()
        initFilesList()
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        mFileClickListener = context as FileClickListener
    }

    override fun onDetach() {
        super.onDetach()
        mFileClickListener = null
    }

    private fun initFilesList() {
        val files = mFile?.let { FileUtils.getFileList(it, mFilter) } ?: emptyList()
        mDirectoryAdapter = DirectoryAdapter(files)

        mDirectoryAdapter.setOnItemClickListener(object : ThrottleClickListener() {
            override fun onItemClickThrottled(view: View, position: Int) {
                mFileClickListener?.onFileClicked(mDirectoryAdapter.getModel(position))
            }
        })

        mDirectoryRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        mDirectoryRecyclerView.adapter = mDirectoryAdapter
        mDirectoryRecyclerView.setEmptyView(mEmptyView)
    }

    private fun initArgs() {
        val arguments = requireArguments()

        if (arguments.containsKey(ARG_FILE)) {
            mFile = arguments.getSerializable(ARG_FILE) as? File
        }

        mFilter = arguments.getSerializable(ARG_FILTER) as? FileFilter
    }

    interface FileClickListener {
        fun onFileClicked(clickedFile: File)
    }

    companion object {
        private const val ARG_FILE = "arg_file_path"
        private const val ARG_FILTER = "arg_filter"

        @JvmStatic
        fun getInstance(
            file: File,
            filter: FileFilter?
        ): DirectoryFragment {
            val instance = DirectoryFragment()

            val args = Bundle()
            args.putSerializable(ARG_FILE, file)
            if (filter != null) {
                args.putSerializable(ARG_FILTER, filter)
            }
            instance.arguments = args

            return instance
        }
    }
}
