package com.limaraya.raya.data

enum class DeleteBehavior {
    AndroidTrash, Permanent;

    internal fun skipTrashPrompt(confirmMoveToTrash: Boolean): Boolean =
        this == AndroidTrash && !confirmMoveToTrash

    internal fun requiresGalleryConfirmation(confirmMoveToTrash: Boolean, forcePermanent: Boolean): Boolean =
        forcePermanent || !skipTrashPrompt(confirmMoveToTrash)
}
