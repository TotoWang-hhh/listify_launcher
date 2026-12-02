/*
 * Copyright 2026, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.allapps

import app.lawnchair.compat.LawnchairQuickstepCompat
import com.android.systemui.shared.system.BlurUtils

object DrawerBlurSupport {
    /** Capability only: temporary cross-window blur changes must not disable the preference. */
    @JvmStatic
    fun isSupported(): Boolean = try {
        LawnchairQuickstepCompat.ATLEAST_R && BlurUtils.supportsBlursOnWindows()
    } catch (_: Throwable) {
        // Hidden window APIs may be unavailable even on otherwise eligible Android versions.
        false
    }
}
