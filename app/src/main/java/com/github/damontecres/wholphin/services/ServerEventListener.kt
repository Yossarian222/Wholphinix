package com.github.damontecres.wholphin.services

import com.github.damontecres.wholphin.BuildConfig
import android.content.Context
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.github.damontecres.wholphin.data.ServerRepository
import com.github.damontecres.wholphin.data.model.JellyfinServer
import com.github.damontecres.wholphin.data.model.JellyfinUser
import com.github.damontecres.wholphin.ui.collectLatestIn
import com.github.damontecres.wholphin.ui.launchDefault
import com.github.damontecres.wholphin.ui.launchIO
import com.github.damontecres.wholphin.ui.nav.Destination
import com.github.damontecres.wholphin.ui.onMain
import com.github.damontecres.wholphin.ui.showToast
import dagger.hilt.android.qualifiers.ActivityContext
import dagger.hilt.android.scopes.ActivityScoped
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.api.sockets.subscribe
import org.jellyfin.sdk.model.api.GeneralCommandMessage
import org.jellyfin.sdk.model.api.GeneralCommandType
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.PlayCommand
import org.jellyfin.sdk.model.api.PlayMessage
import org.jellyfin.sdk.model.api.PlayRequest
import org.jellyfin.sdk.model.api.UserUpdatedMessage
import org.jellyfin.sdk.model.extensions.ticks
import timber.log.Timber
import javax.inject.Inject

/**
 * Listens for basic messages from the server such as messages
 */
@ActivityScoped
class ServerEventListener
    @Inject
    constructor(
        @param:ActivityContext private val context: Context,
        private val api: ApiClient,
        private val serverRepository: ServerRepository,
        private val navigationManager: NavigationManager,
        private val tvMessageService: TvMessageService,
        private val deviceStatusService: DeviceStatusService,
    ) : DefaultLifecycleObserver {
        private val activity = (context as AppCompatActivity)

        private var listenJob: Job? = null

        init {
            activity.lifecycle.addObserver(this)
            serverRepository.current.collectLatestIn(activity.lifecycleScope) {
                Timber.d("New user/server: %s", it)
                listenJob?.cancel()
                if (it != null) {
                    init(it.server, it.user)
                }
            }
        }

        fun init(
            server: JellyfinServer?,
            user: JellyfinUser?,
        ) {
            if (server != null && user != null && api.baseUrl != null && api.accessToken != null) {
                // CPU, temperature… for Claude / Telka (#52)
                deviceStatusService.start()
                (context as AppCompatActivity).lifecycleScope.launchIO {
                    api.sessionApi.postCapabilities(
                        playableMediaTypes = listOf(MediaType.VIDEO),
                        supportedCommands =
                            listOf(
                                GeneralCommandType.DISPLAY_MESSAGE,
                                GeneralCommandType.SEND_STRING,
                                // Handled by PlaybackViewModel while a video is playing
                                GeneralCommandType.SET_AUDIO_STREAM_INDEX,
                                GeneralCommandType.SET_SUBTITLE_STREAM_INDEX,
                            ),
                        // Lite build: not remote controllable, so jellyfin-mcp always picks the TV
                        supportsMediaControl = BuildConfig.TV_HUB,
                    )
                    subscribeToWebSocket()
                }
            }
        }

        fun subscribeToWebSocket() {
            Timber.v("Subscribing to WebSocket")
            listenJob?.cancel()
            listenJob =
                activity.lifecycleScope.launchDefault {
                    try {
                        // Launch multiple listeners, but stop all if one fails
                        coroutineScope {
                            api.webSocket
                                .subscribe<GeneralCommandMessage>()
                                .onEach { message ->
                                    Timber.v(
                                        "Got GeneralCommandMessage: %s",
                                        message.data?.name,
                                    )
                                    when (message.data?.name) {
                                        GeneralCommandType.DISPLAY_MESSAGE -> {
                                            // Shown over everything, also over the player, without taking focus
                                            val args = message.data?.arguments.orEmpty()
                                            val text = args["Text"] ?: args["String"]
                                            if (!text.isNullOrBlank()) {
                                                tvMessageService.show(
                                                    title = args["Header"],
                                                    text = text,
                                                    timeoutMs = args["TimeoutMs"]?.toLongOrNull(),
                                                    source = TvMessageSource.TELKA,
                                                )
                                            }
                                        }

                                        GeneralCommandType.SEND_STRING -> {
                                            if (message.data?.arguments?.get("String") == DeviceStatusService.REPORT_REQUEST) {
                                                // jellyfin-mcp wants a fresh device status, nothing to show
                                                deviceStatusService.reportNow()
                                                return@onEach
                                            }
                                            val header = message.data?.arguments["Header"]
                                            val text =
                                                message.data?.arguments["Text"]
                                                    ?: message.data?.arguments["String"]
                                            val toast =
                                                listOfNotNull(header, text)
                                                    .joinToString("\n")
                                            if (toast.isNotBlank()) {
                                                showToast(context, toast, Toast.LENGTH_LONG)
                                            }
                                        }

                                        else -> {
                                            Timber.v(
                                                "Ignoring GeneralCommandMessage: %s",
                                                message.data?.name,
                                            )
                                        }
                                    }
                                }.catch { ex ->
                                    Timber.e(ex, "Error in general message websocket subscription")
                                }.launchIn(this@coroutineScope)

                            api.webSocket
                                .subscribe<PlayMessage>()
                                .onEach { message ->
                                    // Caught here, a failing request must not end the subscription
                                    try {
                                        message.data?.let { handlePlayRequest(it) }
                                    } catch (ex: CancellationException) {
                                        throw ex
                                    } catch (ex: Exception) {
                                        Timber.e(ex, "Error handling play request")
                                    }
                                }.catch { ex ->
                                    Timber.e(ex, "Error in play message websocket subscription")
                                }.launchIn(this@coroutineScope)

                            api.webSocket
                                .subscribe<UserUpdatedMessage>()
                                .catch { ex ->
                                    Timber.e(ex, "Error in user updated websocket subscription")
                                }.collectLatestIn(this@coroutineScope) { msg ->
                                    Timber.v("Got updated user: %s", msg.data?.id)
                                    msg.data?.let { serverRepository.updateUserDto(it) }
                                }
                        }
                    } catch (ex: CancellationException) {
                        throw ex
                    } catch (ex: Exception) {
                        Timber.e(ex, "Error in websocket connection")
                        if (activity.lifecycleScope.isActive) {
                            subscribeToWebSocket()
                        }
                    }
                }
        }

        /**
         * Remote "play this" from another Jellyfin client (or the Claude MCP bridge).
         * Only PlayNow is supported; the first item is played, replacing any current playback.
         */
        private suspend fun handlePlayRequest(request: PlayRequest) {
            Timber.i("Got PlayRequest: %s items, command=%s", request.itemIds?.size, request.playCommand)
            if (request.playCommand != PlayCommand.PLAY_NOW) {
                Timber.w("Ignoring unsupported play command %s", request.playCommand)
                return
            }
            val itemId = request.itemIds?.firstOrNull() ?: return
            val positionMs =
                request.startPositionTicks
                    ?.ticks
                    ?.inWholeMilliseconds
                    ?.coerceAtLeast(0L) ?: 0L
            onMain {
                val top = navigationManager.backStack.lastOrNull()
                if (top is Destination.Playback || top is Destination.PlaybackList) {
                    // Don't stack players on top of each other
                    navigationManager.goBack()
                }
                navigationManager.navigateTo(Destination.Playback(itemId = itemId, positionMs = positionMs))
            }
        }

        override fun onResume(owner: LifecycleOwner) {
            serverRepository.current.value?.let { init(it.server, it.user) }
        }

        override fun onPause(owner: LifecycleOwner) {
            Timber.v("Cancelling WebSocket")
            listenJob?.cancel()
        }

        override fun onStop(owner: LifecycleOwner) {
            Timber.v("Cancelling WebSocket")
            listenJob?.cancel()
        }
    }
