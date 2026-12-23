package io.github.saif64.bubblephone.call

import io.github.saif64.bubblephone.R

/**
 * The icons of the call screens, the island and its sheets (1.4.1): iOS-shaped filled icons from Framework7 Icons
 * (MIT License, `assets/licenses/LICENSE-framework7-icons.txt`), each cropped to its shape so [share] alone sets how wide it shows. The rest of the app keeps
 * [io.github.saif64.bubblephone.design.BubbleIcons].
 */
internal object CallIcons {
    val Speaker = R.drawable.ic_call_speaker
    val Mute = R.drawable.ic_call_mute
    val Hold = R.drawable.ic_call_hold
    val Keypad = R.drawable.ic_call_keypad
    val End = R.drawable.ic_call_end
    val Answer = R.drawable.ic_call_answer
    val Message = R.drawable.ic_call_message
    val Later = R.drawable.ic_call_later
    val More = R.drawable.ic_call_more
    val Edit = R.drawable.ic_call_edit
    val Info = R.drawable.ic_call_info
    val Add = R.drawable.ic_call_add
    val Bluetooth = R.drawable.ic_call_bluetooth
    val Delivery = R.drawable.ic_call_delivery
    val Birthday = R.drawable.ic_call_birthday
    val Note = R.drawable.ic_call_note

    /**
     * How big an icon's box is, as a share of the circle it sits in, so its visible shape is as wide as in the
     * owner's iOS 27 picture (speaker 8.8%, hold 4.2%, mute 5.6%, more 6.1%, end 7.5%, keypad 6.4% of the screen
     * width on a 19.8% circle).
     */
    fun share(icon: Int): Float =
        when (icon) {
            Speaker -> 0.444f
            Hold -> 0.283f
            Mute -> 0.321f
            More -> 0.308f
            End -> 0.379f
            Keypad -> 0.323f
            Answer -> 0.4f
            Bluetooth -> 0.4f
            Edit -> 0.46f
            else -> 0.42f
        }
}
