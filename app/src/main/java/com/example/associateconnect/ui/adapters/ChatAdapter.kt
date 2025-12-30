package com.example.associateconnect.ui.adapters

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.associateconnect.data.model.ChatMessage
import com.example.associateconnect.R
import java.text.SimpleDateFormat
import java.util.Locale

class ChatAdapter(
    private val context: Context,
    private val currentUserId: String,
    private val senderProfileImage: String = "",
    private val receiverProfileImage: String = "",
    private val onMessageLongClick: (ChatMessage) -> Unit
) : RecyclerView.Adapter<ChatAdapter.ChatViewHolder>() {

    private val messages = mutableListOf<ChatMessage>()

    fun setMessages(newMessages: List<ChatMessage>) {
        messages.clear()
        messages.addAll(newMessages)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val view = LayoutInflater.from(context).inflate(R.layout.item_chat_message, parent, false)
        return ChatViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        val message = messages[position]
        holder.bind(message)
    }

    override fun getItemCount(): Int = messages.size

    // Audio Management
    private var mediaPlayer: android.media.MediaPlayer? = null
    private var currentPlayingPosition: Int = -1
    private var updateHandler = android.os.Handler(android.os.Looper.getMainLooper())

    inner class ChatViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val layoutSender: LinearLayout = itemView.findViewById(R.id.layoutSender)
        private val layoutReceiver: LinearLayout = itemView.findViewById(R.id.layoutReceiver)

        // Sender Views
        private val tvSenderMessage: TextView = itemView.findViewById(R.id.tvSenderMessage)
        private val ivSenderImage: ImageView = itemView.findViewById(R.id.ivSenderImage)
        private val ivSenderProfile: de.hdodenhof.circleimageview.CircleImageView = itemView.findViewById(R.id.ivSenderProfile)
        private val layoutSenderDoc: LinearLayout = itemView.findViewById(R.id.layoutSenderDoc)
        private val tvSenderDocName: TextView = itemView.findViewById(R.id.tvSenderDocName)
        private val tvSenderTime: TextView = itemView.findViewById(R.id.tvSenderTime)
        
        // Sender Audio
        private val layoutSenderAudio: LinearLayout = itemView.findViewById(R.id.layoutSenderAudio)
        private val ivSenderPlayPause: ImageView = itemView.findViewById(R.id.ivSenderPlayPause)
        private val seekBarSenderAudio: android.widget.SeekBar = itemView.findViewById(R.id.seekBarSenderAudio)
        private val tvSenderAudioDuration: TextView = itemView.findViewById(R.id.tvSenderAudioDuration)

        // Receiver Views
        private val tvReceiverMessage: TextView = itemView.findViewById(R.id.tvReceiverMessage)
        private val ivReceiverImage: ImageView = itemView.findViewById(R.id.ivReceiverImage)
        private val ivReceiverProfile: de.hdodenhof.circleimageview.CircleImageView = itemView.findViewById(R.id.ivReceiverProfile)
        private val layoutReceiverDoc: LinearLayout = itemView.findViewById(R.id.layoutReceiverDoc)
        private val tvReceiverDocName: TextView = itemView.findViewById(R.id.tvReceiverDocName)
        private val tvReceiverTime: TextView = itemView.findViewById(R.id.tvReceiverTime)
        
        // Receiver Audio
        private val layoutReceiverAudio: LinearLayout = itemView.findViewById(R.id.layoutReceiverAudio)
        private val ivReceiverPlayPause: ImageView = itemView.findViewById(R.id.ivReceiverPlayPause)
        private val seekBarReceiverAudio: android.widget.SeekBar = itemView.findViewById(R.id.seekBarReceiverAudio)
        private val tvReceiverAudioDuration: TextView = itemView.findViewById(R.id.tvReceiverAudioDuration)

        fun bind(message: ChatMessage) {
            val isMe = message.senderId == currentUserId
            val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
            val formattedTime = if (message.timestamp != null) timeFormat.format(message.timestamp.toDate()) else ""

            if (isMe) {
                // Show Sender Layout
                layoutSender.visibility = View.VISIBLE
                layoutReceiver.visibility = View.GONE
                tvSenderTime.text = formattedTime

                // Load sender profile image
                if (senderProfileImage.isNotEmpty()) {
                    Glide.with(context)
                        .load(senderProfileImage)
                        .placeholder(R.drawable.user)
                        .error(R.drawable.user)
                        .into(ivSenderProfile)
                } else {
                    ivSenderProfile.setImageResource(R.drawable.user)
                }

                resetSenderVisibility()
                
                when (message.type) {
                    "text" -> {
                        tvSenderMessage.visibility = View.VISIBLE
                        tvSenderMessage.text = message.content
                    }
                    "image" -> {
                        ivSenderImage.visibility = View.VISIBLE
                        Glide.with(context).load(message.content).placeholder(R.drawable.user).into(ivSenderImage)
                    }
                    "document" -> {
                        layoutSenderDoc.visibility = View.VISIBLE
                        tvSenderDocName.text = message.name
                        layoutSenderDoc.setOnClickListener { openDocument(message.content) }
                    }
                    "audio" -> {
                        layoutSenderAudio.visibility = View.VISIBLE
                        setupAudioPlayer(message.content, ivSenderPlayPause, seekBarSenderAudio, tvSenderAudioDuration, adapterPosition)
                    }
                }
                
                 itemView.setOnLongClickListener {
                    onMessageLongClick(message)
                    true
                }

            } else {
                // Show Receiver Layout
                layoutSender.visibility = View.GONE
                layoutReceiver.visibility = View.VISIBLE
                tvReceiverTime.text = formattedTime

                // Load receiver profile image
                if (receiverProfileImage.isNotEmpty()) {
                    Glide.with(context)
                        .load(receiverProfileImage)
                        .placeholder(R.drawable.user)
                        .error(R.drawable.user)
                        .into(ivReceiverProfile)
                } else {
                    ivReceiverProfile.setImageResource(R.drawable.user)
                }

                resetReceiverVisibility()

                when (message.type) {
                    "text" -> {
                        tvReceiverMessage.visibility = View.VISIBLE
                        tvReceiverMessage.text = message.content
                    }
                    "image" -> {
                        ivReceiverImage.visibility = View.VISIBLE
                        Glide.with(context).load(message.content).placeholder(R.drawable.user).into(ivReceiverImage)
                    }
                    "document" -> {
                        layoutReceiverDoc.visibility = View.VISIBLE
                        tvReceiverDocName.text = message.name
                        layoutReceiverDoc.setOnClickListener { openDocument(message.content) }
                    }
                    "audio" -> {
                        layoutReceiverAudio.visibility = View.VISIBLE
                        setupAudioPlayer(message.content, ivReceiverPlayPause, seekBarReceiverAudio, tvReceiverAudioDuration, adapterPosition)
                    }
                }
                itemView.setOnLongClickListener(null)
            }
        }
        
        private fun resetSenderVisibility() {
            tvSenderMessage.visibility = View.GONE
            ivSenderImage.visibility = View.GONE
            layoutSenderDoc.visibility = View.GONE
            layoutSenderAudio.visibility = View.GONE
        }
        
        private fun resetReceiverVisibility() {
            tvReceiverMessage.visibility = View.GONE
            ivReceiverImage.visibility = View.GONE
            layoutReceiverDoc.visibility = View.GONE
            layoutReceiverAudio.visibility = View.GONE
        }
        
        private fun setupAudioPlayer(url: String, playPauseBtn: ImageView, seekBar: android.widget.SeekBar, durationText: TextView, position: Int) {
             val isPlayingThis = currentPlayingPosition == position
             playPauseBtn.setImageResource(if (isPlayingThis && mediaPlayer?.isPlaying == true) R.drawable.ic_pause else R.drawable.ic_play_arrow)
             
             if (isPlayingThis && mediaPlayer != null) {
                 seekBar.progress = mediaPlayer!!.currentPosition
                 seekBar.max = mediaPlayer!!.duration
             } else {
                 seekBar.progress = 0
             }

             playPauseBtn.setOnClickListener {
                 if (currentPlayingPosition == position) {
                     // Toggle Play/Pause
                     if (mediaPlayer?.isPlaying == true) {
                         mediaPlayer?.pause()
                         playPauseBtn.setImageResource(R.drawable.ic_play_arrow)
                     } else {
                         mediaPlayer?.start()
                         playPauseBtn.setImageResource(R.drawable.ic_pause)
                         startSeekBarUpdater(seekBar, position)
                     }
                 } else {
                     // Start New
                     releaseMediaPlayer()
                     currentPlayingPosition = position
                     notifyDataSetChanged() // Reset UI for others
                     
                     mediaPlayer = android.media.MediaPlayer().apply {
                         setDataSource(url)
                         prepareAsync()
                         setOnPreparedListener { mp ->
                             mp.start()
                             seekBar.max = mp.duration
                             playPauseBtn.setImageResource(R.drawable.ic_pause)
                             startSeekBarUpdater(seekBar, position)
                         }
                         setOnCompletionListener {
                             playPauseBtn.setImageResource(R.drawable.ic_play_arrow)
                             seekBar.progress = 0
                             currentPlayingPosition = -1
                         }
                     }
                 }
             }
        }
        
        private fun startSeekBarUpdater(seekBar: android.widget.SeekBar, position: Int) {
            updateHandler.post(object : Runnable {
                override fun run() {
                    if (currentPlayingPosition == position && mediaPlayer?.isPlaying == true) {
                        seekBar.progress = mediaPlayer!!.currentPosition
                        updateHandler.postDelayed(this, 100)
                    }
                }
            })
        }

        private fun openDocument(url: String) {
            try {
                val intent = Intent(Intent.ACTION_VIEW)
                intent.data = Uri.parse(url)
                context.startActivity(intent)
            } catch (e: Exception) {
            }
        }
    }
    
    private fun releaseMediaPlayer() {
        mediaPlayer?.release()
        mediaPlayer = null
        currentPlayingPosition = -1
        updateHandler.removeCallbacksAndMessages(null)
    }
    
    // Call this from Activity onDestroy
    fun cleanup() {
        releaseMediaPlayer()
    }
}
