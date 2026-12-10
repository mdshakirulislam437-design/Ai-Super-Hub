package com.example.video.timeline

enum class TimelineOperationType {
    CLIP_ADDED,
    CLIP_REMOVED,
    CLIP_MOVED,
    CLIP_TRIMMED,
    CLIP_SPLIT,
    CLIP_DUPLICATED,
    TEXT_CHANGED,
    LAYER_CHANGED,
    VOLUME_CHANGED,
    TRACK_CHANGED,
    TRANSFORM_CHANGED,
    EFFECT_CHANGED
}

data class TimelineHistoryEntry(
    val operationType: TimelineOperationType,
    val description: String,
    val beforeState: TimelineProjectState,
    val afterState: TimelineProjectState
)

class TimelineHistoryManager(
    val maxHistorySize: Int = DEFAULT_MAX_HISTORY_SIZE
) {
    private val undoStack = ArrayDeque<TimelineHistoryEntry>()
    private val redoStack = ArrayDeque<TimelineHistoryEntry>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoSize: Int get() = undoStack.size
    val redoSize: Int get() = redoStack.size
    val nextUndoDescription: String? get() = undoStack.lastOrNull()?.description
    val nextRedoDescription: String? get() = redoStack.lastOrNull()?.description

    fun record(
        operationType: TimelineOperationType,
        description: String,
        beforeState: TimelineProjectState,
        afterState: TimelineProjectState
    ) {
        if (beforeState == afterState) return
        if (undoStack.size >= maxHistorySize) {
            undoStack.removeFirst()
        }
        undoStack.addLast(
            TimelineHistoryEntry(
                operationType = operationType,
                description = description,
                beforeState = beforeState,
                afterState = afterState
            )
        )
        redoStack.clear()
    }

    fun undo(currentState: TimelineProjectState): TimelineProjectState? {
        val entry = undoStack.removeLastOrNull() ?: return null
        if (redoStack.size >= maxHistorySize) {
            redoStack.removeFirst()
        }
        redoStack.addLast(entry.copy(afterState = currentState))
        return entry.beforeState
    }

    fun redo(currentState: TimelineProjectState): TimelineProjectState? {
        val entry = redoStack.removeLastOrNull() ?: return null
        if (undoStack.size >= maxHistorySize) {
            undoStack.removeFirst()
        }
        undoStack.addLast(entry.copy(beforeState = currentState))
        return entry.afterState
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }

    companion object {
        const val DEFAULT_MAX_HISTORY_SIZE = 40
    }
}
