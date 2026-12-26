package tv.aura.tv

import android.view.KeyEvent

object RemoteKeys {
    fun digit(code: Int): Int? = when (code) {
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> code - KeyEvent.KEYCODE_0
        in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> code - KeyEvent.KEYCODE_NUMPAD_0
        else -> null
    }

    fun isChannelUp(code: Int) =
        code == KeyEvent.KEYCODE_CHANNEL_UP || code == KeyEvent.KEYCODE_PAGE_UP

    fun isChannelDown(code: Int) =
        code == KeyEvent.KEYCODE_CHANNEL_DOWN || code == KeyEvent.KEYCODE_PAGE_DOWN

    fun isSelect(code: Int) =
        code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER ||
            code == KeyEvent.KEYCODE_NUMPAD_ENTER

    fun isFavorite(code: Int) = code == KeyEvent.KEYCODE_F || code == KeyEvent.KEYCODE_PROG_RED
    fun isStats(code: Int) = code == KeyEvent.KEYCODE_S || code == KeyEvent.KEYCODE_PROG_GREEN
    fun isFullscreenToggle(code: Int) = code == KeyEvent.KEYCODE_PROG_BLUE
    fun isMenu(code: Int) = code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_INFO

    fun isPlayPause(code: Int) =
        code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || code == KeyEvent.KEYCODE_MEDIA_PLAY ||
            code == KeyEvent.KEYCODE_MEDIA_PAUSE
}
