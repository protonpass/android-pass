/*
 * Copyright (c) 2023-2026 Proton AG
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

package proton.android.pass.data.impl.usecases

import android.content.Context
import android.content.res.Resources
import dagger.hilt.android.qualifiers.ApplicationContext
import proton.android.pass.data.api.usecases.GetPublicSuffixList
import proton.android.pass.data.api.usecases.PublicSuffixRules
import proton.android.pass.data.impl.R
import proton.android.pass.data.impl.url.IdnNormalizer
import proton.android.pass.log.api.PassLogger
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GetPublicSuffixListImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : GetPublicSuffixList {

    @Volatile
    private var suffixes: PublicSuffixRules? = null

    override fun invoke(): Result<PublicSuffixRules> {
        suffixes?.let { return Result.success(it) }
        return synchronized(this) {
            suffixes?.let { return@synchronized Result.success(it) }
            loadSuffixes().onSuccess { suffixes = it }
        }
    }

    private fun loadSuffixes(): Result<PublicSuffixRules> = try {
        val contents = context.resources
            .openRawResource(R.raw.public_suffix_list)
            .bufferedReader()
            .use { it.readText() }

        Result.success(parsePublicSuffixRules(contents.lineSequence()))
    } catch (e: IOException) {
        PassLogger.e(TAG, e, "Error reading public_suffix_list")
        Result.failure(e)
    } catch (e: Resources.NotFoundException) {
        PassLogger.e(TAG, e, "Error reading public_suffix_list")
        Result.failure(e)
    }

    companion object {
        private const val TAG = "GetPublicSuffixListImpl"
    }
}

private const val ASCII_LIMIT = 128

// IDN rules are stored in Unicode while browsers serialize hosts as Punycode,
// so both representations are kept to match either form.
internal fun parsePublicSuffixRules(lines: Sequence<String>): PublicSuffixRules {
    val exact = mutableSetOf<String>()
    val wildcardBases = mutableSetOf<String>()
    val exceptions = mutableSetOf<String>()

    fun MutableSet<String>.addRule(rule: String) {
        add(rule)
        add(if (rule.all { it.code < ASCII_LIMIT }) rule.lowercase() else IdnNormalizer.toAscii(rule))
    }

    lines.filter { it.isNotBlank() }.forEach { line ->
        when {
            line.startsWith("*.") -> wildcardBases.addRule(line.removePrefix("*."))
            line.startsWith("!") -> exceptions.addRule(line.removePrefix("!"))
            else -> exact.addRule(line)
        }
    }
    return PublicSuffixRules(exact, wildcardBases, exceptions)
}



