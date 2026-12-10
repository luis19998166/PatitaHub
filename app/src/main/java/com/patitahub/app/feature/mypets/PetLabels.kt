package com.patitahub.app.feature.mypets

import androidx.annotation.StringRes
import com.patitahub.app.R
import com.patitahub.app.core.model.PetSex
import com.patitahub.app.core.model.ReminderKind
import com.patitahub.app.core.model.ReminderRepeat

@StringRes
fun ReminderKind.labelRes(): Int = when (this) {
    ReminderKind.VACCINE -> R.string.reminder_kind_vaccine
    ReminderKind.DEWORMING -> R.string.reminder_kind_deworming
    ReminderKind.BATH -> R.string.reminder_kind_bath
    ReminderKind.CHECKUP -> R.string.reminder_kind_checkup
    ReminderKind.MEDICATION -> R.string.reminder_kind_medication
    ReminderKind.OTHER -> R.string.reminder_kind_other
}

@StringRes
fun ReminderRepeat.labelRes(): Int = when (this) {
    ReminderRepeat.NONE -> R.string.reminder_repeat_none
    ReminderRepeat.WEEKLY -> R.string.reminder_repeat_weekly
    ReminderRepeat.MONTHLY -> R.string.reminder_repeat_monthly
    ReminderRepeat.YEARLY -> R.string.reminder_repeat_yearly
}

@StringRes
fun PetSex.labelRes(): Int = when (this) {
    PetSex.MALE -> R.string.pet_sex_male
    PetSex.FEMALE -> R.string.pet_sex_female
    PetSex.UNKNOWN -> R.string.pet_sex_unknown
}
