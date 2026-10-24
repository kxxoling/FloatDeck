package app.floatdeck.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 应用级 DataStore 单例。 */
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
)

/**
 * 用户设置持久化仓库。
 *
 * 使用 Jetpack DataStore（Preferences）存储模板 ID、壁纸 URI 和立绘特效。
 */
class SettingsRepository(
    private val context: Context,
) {
    companion object {
        private val KEY_TEMPLATE = stringPreferencesKey("template_id")
        private val KEY_WALLPAPER_URI = stringPreferencesKey("wallpaper_uri")
        private val KEY_PORTRAIT_EFFECT = stringPreferencesKey("portrait_effect")
        private val KEY_DRAG_ENABLED = booleanPreferencesKey("drag_enabled")
        private val KEY_FRAME_RATE_MODE = stringPreferencesKey("frame_rate_mode")
        private val KEY_TILT_SENSITIVITY = floatPreferencesKey("tilt_sensitivity")
        private val KEY_SWAY_ENABLED = booleanPreferencesKey("sway_enabled")
        private val KEY_SWAY_AMPLITUDE = floatPreferencesKey("sway_amplitude")
        private val KEY_PORTRAIT_TILT = floatPreferencesKey("portrait_tilt")
        private val KEY_PORTRAIT_TILT_SYMMETRIC = booleanPreferencesKey("portrait_tilt_symmetric")
        private val KEY_PLACEMENT_LOCK_TOP = floatPreferencesKey(PlacementMargins.PREF_LOCK_TOP)
        private val KEY_PLACEMENT_LOCK_BOTTOM = floatPreferencesKey(PlacementMargins.PREF_LOCK_BOTTOM)
        private val KEY_PLACEMENT_LOCK_SIDE = floatPreferencesKey(PlacementMargins.PREF_LOCK_SIDE)
        private val KEY_PLACEMENT_HOME_SIDE = floatPreferencesKey(PlacementMargins.PREF_HOME_SIDE)
    }

    /** 当前选中的模板 ID。 */
    val templateId: Flow<String> =
        context.dataStore.data.map { prefs ->
            prefs[KEY_TEMPLATE] ?: ""
        }

    /** 用户自定义壁纸 URI（为 null 时使用模板内置壁纸）。 */
    val wallpaperUri: Flow<String?> =
        context.dataStore.data.map { prefs ->
            prefs[KEY_WALLPAPER_URI]
        }

    /** 立绘特效选择，默认无。 */
    val portraitEffect: Flow<PortraitEffect> =
        context.dataStore.data.map { prefs ->
            PortraitEffect.fromKey(prefs[KEY_PORTRAIT_EFFECT] ?: "none")
        }

    /** 保存模板 ID。 */
    suspend fun setTemplate(id: String) {
        context.dataStore.edit { it[KEY_TEMPLATE] = id }
        // 同步写入 SharedPreferences，供壁纸服务同步读取
        context
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("template_id", id)
            .apply()
    }

    /** 保存立绘特效。 */
    suspend fun setPortraitEffect(effect: PortraitEffect) {
        context.dataStore.edit { it[KEY_PORTRAIT_EFFECT] = effect.key }
        context
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("portrait_effect", effect.key)
            .apply()
    }

    /** Whether portrait drag is enabled, default true. */
    val dragEnabled: Flow<Boolean> =
        context.dataStore.data.map { prefs ->
            prefs[KEY_DRAG_ENABLED] ?: true
        }

    /** Save portrait drag enabled state. */
    suspend fun setDragEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DRAG_ENABLED] = enabled }
        context
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("drag_enabled", enabled)
            .apply()
    }

    /** Save wallpaper URI (null removes it, reverting to the built-in wallpaper). */
    suspend fun setWallpaperUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri != null) {
                prefs[KEY_WALLPAPER_URI] = uri
            } else {
                prefs.remove(KEY_WALLPAPER_URI)
            }
        }
    }

    /** Render frame rate mode: auto | half | third | quarter (of max refresh). */
    val frameRateMode: Flow<String> =
        context.dataStore.data.map { prefs ->
            prefs[KEY_FRAME_RATE_MODE] ?: "auto"
        }

    /** Save the frame rate mode. */
    suspend fun setFrameRateMode(mode: String) {
        context.dataStore.edit { it[KEY_FRAME_RATE_MODE] = mode }
        context
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("frame_rate_mode", mode)
            .apply()
    }

    /** Gyroscope parallax sensitivity multiplier, default 1.0 (100%). */
    val tiltSensitivity: Flow<Float> =
        context.dataStore.data.map { prefs ->
            prefs[KEY_TILT_SENSITIVITY] ?: 1f
        }

    /** Save the tilt parallax sensitivity multiplier. */
    suspend fun setTiltSensitivity(value: Float) {
        context.dataStore.edit { it[KEY_TILT_SENSITIVITY] = value }
        context
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .putFloat("tilt_sensitivity", value)
            .apply()
    }

    /** Whether the portrait idle sway is enabled, default true. */
    val swayEnabled: Flow<Boolean> =
        context.dataStore.data.map { prefs ->
            prefs[KEY_SWAY_ENABLED] ?: true
        }

    /** Save the portrait sway enabled state. */
    suspend fun setSwayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SWAY_ENABLED] = enabled }
        context
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("sway_enabled", enabled)
            .apply()
    }

    /** Portrait idle sway amplitude multiplier, default 1.0 (100%). */
    val swayAmplitude: Flow<Float> =
        context.dataStore.data.map { prefs ->
            prefs[KEY_SWAY_AMPLITUDE] ?: 1f
        }

    /** Save the portrait sway amplitude multiplier. */
    suspend fun setSwayAmplitude(value: Float) {
        context.dataStore.edit { it[KEY_SWAY_AMPLITUDE] = value }
        context
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .putFloat("sway_amplitude", value)
            .apply()
    }

    /** Portrait tilt angle offset in degrees, default 0 (template defaults). */
    val portraitTilt: Flow<Float> =
        context.dataStore.data.map { prefs ->
            prefs[KEY_PORTRAIT_TILT] ?: 0f
        }

    /** Save the portrait tilt angle offset. */
    suspend fun setPortraitTilt(value: Float) {
        context.dataStore.edit { it[KEY_PORTRAIT_TILT] = value }
        context
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .putFloat("portrait_tilt", value)
            .apply()
    }

    /** Whether left/right portraits tilt symmetrically (mirrored), default true. */
    val portraitTiltSymmetric: Flow<Boolean> =
        context.dataStore.data.map { prefs ->
            prefs[KEY_PORTRAIT_TILT_SYMMETRIC] ?: true
        }

    /** Save the tilt symmetry mode. */
    suspend fun setPortraitTiltSymmetric(value: Boolean) {
        context.dataStore.edit { it[KEY_PORTRAIT_TILT_SYMMETRIC] = value }
        context
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("portrait_tilt_symmetric", value)
            .apply()
    }

    /** Portrait placement margins, defaulting to [PlacementMargins.DEFAULT]. */
    val placementMargins: Flow<PlacementMargins> =
        context.dataStore.data.map { prefs ->
            PlacementMargins(
                lockTop = prefs[KEY_PLACEMENT_LOCK_TOP] ?: PlacementMargins.LOCK_TOP,
                lockBottom = prefs[KEY_PLACEMENT_LOCK_BOTTOM] ?: PlacementMargins.LOCK_BOTTOM,
                lockSide = prefs[KEY_PLACEMENT_LOCK_SIDE] ?: PlacementMargins.LOCK_SIDE,
                homeSide = prefs[KEY_PLACEMENT_HOME_SIDE] ?: PlacementMargins.HOME_SIDE,
            )
        }

    /** Save the portrait placement margins. */
    suspend fun setPlacementMargins(margins: PlacementMargins) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PLACEMENT_LOCK_TOP] = margins.lockTop
            prefs[KEY_PLACEMENT_LOCK_BOTTOM] = margins.lockBottom
            prefs[KEY_PLACEMENT_LOCK_SIDE] = margins.lockSide
            prefs[KEY_PLACEMENT_HOME_SIDE] = margins.homeSide
        }
        context
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .putFloat(PlacementMargins.PREF_LOCK_TOP, margins.lockTop)
            .putFloat(PlacementMargins.PREF_LOCK_BOTTOM, margins.lockBottom)
            .putFloat(PlacementMargins.PREF_LOCK_SIDE, margins.lockSide)
            .putFloat(PlacementMargins.PREF_HOME_SIDE, margins.homeSide)
            .apply()
    }
}
