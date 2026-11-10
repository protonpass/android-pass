/*
 * Copyright (c) 2024-2026 Proton AG
 * This file is part of Proton AG and Proton Pass.
 *
 * Proton Pass is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Proton Pass is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Proton Pass.  If not, see <https://www.gnu.org/licenses/>.
 */

package proton.android.pass.data.api.errors

object ErrorCodes {

    const val ITEM_DOES_NOT_EXIST = 2501

    const val INVALID_INVITE_TOKEN = 2001

    val INVITE_NO_LONGER_VALID_CODES = setOf(ITEM_DOES_NOT_EXIST, INVALID_INVITE_TOKEN)

    const val FREE_USER_INVITED = 2011

    const val INVALID_VERIFICATION_CODE = 2001

    const val INVALID_VERIFICATION_CODE_LIMIT = 2011

    const val RESEND_SHARE_INVITE_LIMIT = 2001

    const val CANNOT_CREATE_INVITE = 2001

    const val EMAIL_ALREADY_IN_USE = 2001

}
