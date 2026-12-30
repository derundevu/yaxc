package io.github.derundevu.yaxc.presentation.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text as semanticsText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcIsLightTheme
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftFill
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftStroke

internal val YaxcTonalFieldShape: Shape = RoundedCornerShape(14.dp)

@Composable
internal fun YaxcSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    clearContentDescription: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val scheme = MaterialTheme.colorScheme
    val muted = YaxcTheme.extendedColors.textMuted
    val isLight = yaxcIsLightTheme()
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val tvGate = rememberTvTextFieldGate(
        readOnly = readOnly,
        enabled = enabled,
        singleLine = true,
        interactionSource = interactionSource,
    )
    val tvFocused = isYaxcTv() && focused
    val bgColor by animateColorAsState(
        targetValue = when {
            focused && isLight -> scheme.surface
            focused -> scheme.surfaceContainerHigh
            isLight -> scheme.surface.copy(alpha = 0.94f)
            else -> scheme.surfaceContainer.copy(alpha = 0.92f)
        },
        animationSpec = tween(160),
        label = "search_field_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            tvFocused -> scheme.primary
            focused -> scheme.primary.copy(alpha = 0.72f)
            else -> Color.Transparent
        },
        animationSpec = tween(160),
        label = "search_field_border",
    )

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .then(tvGate.modifier)
            .semantics { semanticsText = AnnotatedString(placeholder) },
        enabled = enabled,
        readOnly = tvGate.effectiveReadOnly,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(scheme.primary),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .clip(CircleShape)
                    .background(bgColor)
                    .border(if (tvFocused) 2.5.dp else 1.dp, borderColor, CircleShape)
                    .padding(start = 14.dp, end = if (value.isNotEmpty()) 4.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = if (focused) scheme.primary else muted,
                    modifier = Modifier.size(18.dp),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = muted,
                            maxLines = 1,
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                    innerTextField()
                }
                if (value.isNotEmpty() && enabled && !readOnly) {
                    IconButton(
                        onClick = { onValueChange("") },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = clearContentDescription,
                            tint = muted,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
internal fun YaxcTonalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    shape: Shape = YaxcTonalFieldShape,
    containerColor: Color = Color.Unspecified,
) {
    val scheme = MaterialTheme.colorScheme
    val muted = YaxcTheme.extendedColors.textMuted
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val tvGate = rememberTvTextFieldGate(
        readOnly = readOnly,
        enabled = enabled,
        singleLine = singleLine,
        interactionSource = interactionSource,
    )

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(tvGate.modifier),
        enabled = enabled,
        readOnly = tvGate.effectiveReadOnly,
        textStyle = textStyle.copy(color = if (enabled) scheme.onSurface else muted),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(if (isError) scheme.error else scheme.primary),
        decorationBox = { innerTextField ->
            TonalFieldDecoration(
                isEmpty = value.isEmpty(),
                focused = focused,
                enabled = enabled,
                isError = isError,
                singleLine = singleLine,
                shape = shape,
                containerColor = containerColor,
                label = label,
                placeholder = placeholder,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                supportingText = supportingText,
                innerTextField = innerTextField,
            )
        },
    )
}

@Composable
internal fun YaxcTonalTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    shape: Shape = YaxcTonalFieldShape,
    containerColor: Color = Color.Unspecified,
) {
    val scheme = MaterialTheme.colorScheme
    val muted = YaxcTheme.extendedColors.textMuted
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val tvGate = rememberTvTextFieldGate(
        readOnly = readOnly,
        enabled = enabled,
        singleLine = singleLine,
        interactionSource = interactionSource,
    )

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(tvGate.modifier),
        enabled = enabled,
        readOnly = tvGate.effectiveReadOnly,
        textStyle = textStyle.copy(color = if (enabled) scheme.onSurface else muted),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(if (isError) scheme.error else scheme.primary),
        decorationBox = { innerTextField ->
            TonalFieldDecoration(
                isEmpty = value.text.isEmpty(),
                focused = focused,
                enabled = enabled,
                isError = isError,
                singleLine = singleLine,
                shape = shape,
                containerColor = containerColor,
                label = label,
                placeholder = placeholder,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                supportingText = supportingText,
                innerTextField = innerTextField,
            )
        },
    )
}

@Composable
internal fun YaxcFlatTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    placeholder: String? = null,
    helperText: String? = null,
    isError: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
) {
    val scheme = MaterialTheme.colorScheme
    val muted = YaxcTheme.extendedColors.textMuted
    val isLight = yaxcIsLightTheme()
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val tvGate = rememberTvTextFieldGate(
        readOnly = readOnly,
        enabled = enabled,
        singleLine = singleLine,
        interactionSource = interactionSource,
    )
    val tvFocused = isYaxcTv() && focused
    val labelColor by animateColorAsState(
        targetValue = when {
            isError -> scheme.error
            focused -> scheme.primary
            else -> muted
        },
        animationSpec = tween(150),
        label = "flat_field_label",
    )
    val wellColor by animateColorAsState(
        targetValue = when {
            isError -> scheme.error.copy(alpha = 0.07f)
            focused -> if (isLight) scheme.surfaceVariant.copy(alpha = 0.42f) else yaxcSoftFill(darkAlpha = 0.055f)
            else -> if (isLight) scheme.surfaceVariant.copy(alpha = 0.24f) else yaxcSoftFill(darkAlpha = 0.028f)
        },
        animationSpec = tween(150),
        label = "flat_field_well",
    )
    val restingStroke = yaxcSoftStroke(darkAlpha = 0.16f, lightAlpha = 0.72f)
    val accentBarColor by animateColorAsState(
        targetValue = when {
            isError -> scheme.error
            focused -> scheme.primary
            else -> restingStroke
        },
        animationSpec = tween(150),
        label = "flat_field_accent",
    )
    val underlineWidth by animateDpAsState(
        targetValue = if (focused || isError) 1.75.dp else 1.dp,
        animationSpec = tween(150),
        label = "flat_field_underline_width",
    )
    val cornerRadius = 10.dp
    val wellShape = RoundedCornerShape(cornerRadius)

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(tvGate.modifier),
        enabled = enabled,
        readOnly = tvGate.effectiveReadOnly,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = if (enabled) scheme.onSurface else muted,
        ),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(if (isError) scheme.error else scheme.primary),
        decorationBox = { innerTextField ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = labelColor,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 34.dp)
                        .clip(wellShape)
                        .background(wellColor)
                        .then(
                            if (tvFocused) {
                                Modifier.border(
                                    width = if (tvGate.editing) 2.5.dp else 2.dp,
                                    color = if (isError) scheme.error else scheme.primary,
                                    shape = wellShape,
                                )
                            } else {
                                Modifier.drawBehind {
                                    val strokePx = underlineWidth.toPx()
                                    val y = size.height - strokePx / 2f
                                    drawLine(
                                        color = accentBarColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = strokePx,
                                    )
                                }
                            },
                        )
                        .padding(
                            horizontal = 10.dp,
                            vertical = if (trailingContent != null) 3.dp else 5.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 20.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (value.isEmpty() && !placeholder.isNullOrBlank()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = muted.copy(alpha = 0.7f),
                            )
                        }
                        innerTextField()
                    }
                    if (trailingContent != null) {
                        CompositionLocalProvider(LocalContentColor provides muted) {
                            trailingContent()
                        }
                    }
                }
                helperText?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) scheme.error else muted,
                    )
                }
            }
        },
    )
}

@Composable
private fun TonalFieldDecoration(
    isEmpty: Boolean,
    focused: Boolean,
    enabled: Boolean,
    isError: Boolean,
    singleLine: Boolean,
    shape: Shape,
    containerColor: Color,
    label: (@Composable () -> Unit)?,
    placeholder: (@Composable () -> Unit)?,
    leadingIcon: (@Composable () -> Unit)?,
    trailingIcon: (@Composable () -> Unit)?,
    supportingText: (@Composable () -> Unit)?,
    innerTextField: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val muted = YaxcTheme.extendedColors.textMuted
    val isLight = yaxcIsLightTheme()
    val baseFill = when {
        containerColor != Color.Unspecified -> containerColor
        isError -> scheme.error.copy(alpha = 0.08f)
        isLight -> scheme.surfaceVariant.copy(alpha = 0.48f)
        else -> yaxcSoftFill(darkAlpha = 0.055f, lightAlpha = 0.48f)
    }
    val focusedFill = when {
        containerColor != Color.Unspecified -> containerColor
        isError -> scheme.error.copy(alpha = 0.11f)
        isLight -> scheme.surfaceVariant.copy(alpha = 0.68f)
        else -> yaxcSoftFill(darkAlpha = 0.085f, lightAlpha = 0.68f)
    }
    val resolvedBg by animateColorAsState(
        targetValue = when {
            !enabled -> baseFill.copy(alpha = baseFill.alpha * 0.6f)
            focused -> focusedFill
            else -> baseFill
        },
        animationSpec = tween(150),
        label = "tonal_field_bg",
    )
    val television = isYaxcTv()
    val tvFocused = television && focused
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> scheme.error.copy(alpha = 0.85f)
            tvFocused -> scheme.primary
            focused -> scheme.primary.copy(alpha = 0.72f)
            else -> Color.Transparent
        },
        animationSpec = tween(150),
        label = "tonal_field_border",
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            isError -> scheme.error
            focused -> scheme.primary
            else -> muted
        },
        animationSpec = tween(150),
        label = "tonal_field_label",
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (label != null) {
            Box(modifier = Modifier.padding(horizontal = 2.dp)) {
                CompositionLocalProvider(
                    LocalContentColor provides labelColor,
                    LocalTextStyle provides MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                ) {
                    label()
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(shape)
                .background(resolvedBg)
                .border(if (tvFocused) 2.5.dp else 1.dp, borderColor, shape)
                .padding(
                    start = if (leadingIcon != null) 10.dp else 14.dp,
                    end = if (trailingIcon != null) 6.dp else 14.dp,
                    top = if (singleLine) 8.dp else 10.dp,
                    bottom = if (singleLine) 8.dp else 10.dp,
                ),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (leadingIcon != null) {
                CompositionLocalProvider(
                    LocalContentColor provides if (focused) scheme.primary else muted,
                ) {
                    leadingIcon()
                }
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (isEmpty && placeholder != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides muted,
                        LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                    ) {
                        placeholder()
                    }
                }
                innerTextField()
            }
            if (trailingIcon != null) {
                CompositionLocalProvider(LocalContentColor provides muted) {
                    trailingIcon()
                }
            }
        }
        if (supportingText != null) {
            Box(modifier = Modifier.padding(horizontal = 2.dp)) {
                CompositionLocalProvider(
                    LocalContentColor provides if (isError) scheme.error else muted,
                    LocalTextStyle provides MaterialTheme.typography.bodySmall,
                ) {
                    supportingText()
                }
            }
        }
    }
}

private data class TvTextFieldGate(
    val effectiveReadOnly: Boolean,
    val editing: Boolean,
    val modifier: Modifier,
)

@Composable
private fun rememberTvTextFieldGate(
    readOnly: Boolean,
    enabled: Boolean,
    singleLine: Boolean,
    interactionSource: MutableInteractionSource,
): TvTextFieldGate {
    val television = isYaxcTv()
    if (!television) {
        return TvTextFieldGate(
            effectiveReadOnly = readOnly,
            editing = !readOnly && enabled,
            modifier = Modifier,
        )
    }
    var editing by remember { mutableStateOf(false) }
    val editable = !readOnly && enabled
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(editable) {
        if (!editable) editing = false
    }
    LaunchedEffect(editing) {
        if (editing) keyboard?.show()
    }
    LaunchedEffect(interactionSource, editable) {
        if (!editable) return@LaunchedEffect
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) {
                editing = true
            }
        }
    }

    // TV activates text fields only on OK/Enter/Tap so D-pad navigation skips past fields without raising the IME.
    val tvModifier = Modifier
        .onFocusChanged { if (!it.isFocused && editing) editing = false }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> {
                    if (!editing && editable) {
                        editing = true
                        true
                    } else {
                        false
                    }
                }
                Key.Back -> {
                    if (editing) {
                        keyboard?.hide()
                        editing = false
                        true
                    } else {
                        false
                    }
                }
                Key.DirectionUp -> {
                    if (!editing || singleLine) {
                        if (editing) {
                            keyboard?.hide()
                            editing = false
                        }
                        focusManager.moveFocus(FocusDirection.Up) || focusManager.moveFocus(FocusDirection.Previous)
                    } else {
                        false
                    }
                }
                Key.DirectionDown -> {
                    if (!editing || singleLine) {
                        if (editing) {
                            keyboard?.hide()
                            editing = false
                        }
                        focusManager.moveFocus(FocusDirection.Down) || focusManager.moveFocus(FocusDirection.Next)
                    } else {
                        false
                    }
                }
                Key.DirectionLeft -> if (!editing) focusManager.moveFocus(FocusDirection.Left) else false
                Key.DirectionRight -> if (!editing) focusManager.moveFocus(FocusDirection.Right) else false
                else -> false
            }
        }

    return TvTextFieldGate(
        effectiveReadOnly = readOnly || !editing,
        editing = editing,
        modifier = tvModifier,
    )
}
