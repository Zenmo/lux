import type { LabelKey } from "./i18n/labels"

/** A message for the pop-up: a row of the text table, with the values for its {placeholders} if it has any. */
export interface PopupMessage {
    readonly key: LabelKey
    readonly vars?: Readonly<Record<string, string | number>>
}

/**
 * The app's one pop-up for a warning or an error. A new message replaces the one on screen, so there is never
 * more than one. The message is kept as a row of the text table rather than as finished text, so it follows a
 * language switch while it is open.
 */
class MessagePopupState {
    current = $state<PopupMessage | null>(null)

    show = (message: PopupMessage): void => {
        this.current = message
    }

    close = (): void => {
        this.current = null
    }
}

export const messagePopup = new MessagePopupState()
