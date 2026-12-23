/*-
 * #%L
 * Chat Assistant Add-on
 * %%
 * Copyright (C) 2023 - 2026 Flowing Code
 * %%
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *      http://www.apache.org/licenses/LICENSE-2.0
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 * #L%
 */
package com.flowingcode.vaadin.addons.chatassistant;

import com.flowingcode.vaadin.addons.chatassistant.model.ChatAssistantMode;
import com.flowingcode.vaadin.addons.chatassistant.model.ChatPresentation;
import com.flowingcode.vaadin.addons.chatassistant.model.FabAction;
import com.flowingcode.vaadin.addons.chatassistant.model.FabMessage;
import com.flowingcode.vaadin.addons.chatassistant.model.FabPosition;
import com.flowingcode.vaadin.addons.chatassistant.model.FabVariant;
import com.flowingcode.vaadin.addons.chatassistant.model.Message;
import com.flowingcode.vaadin.addons.chatassistant.model.ResizeIndicatorStyle;
import com.flowingcode.vaadin.addons.chatassistant.model.WindowVariant;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.ClientCallable;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.KeyModifier;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.HasComponents;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.SvgIcon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.messages.MessageInput;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.popover.PopoverPosition;
import com.vaadin.flow.component.virtuallist.VirtualList;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.dom.Style;
import com.vaadin.flow.dom.Style.AlignItems;
import com.vaadin.flow.dom.Style.AlignSelf;
import com.vaadin.flow.dom.Style.Display;
import com.vaadin.flow.dom.Style.Position;
import com.vaadin.flow.function.SerializableRunnable;
import com.vaadin.flow.function.SerializableSupplier;
import com.vaadin.flow.shared.Registration;
import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Component that allows to create a floating chat button that will open a chat window that can be
 * used to provide a chat assistant feature.
 *
 * <p>Only one {@code ChatAssistant} is supported per {@link UI}: the FAB and chat window are
 * UI-level surfaces. If a second instance is attached to the same UI it stays inactive and hidden
 * (a warning is logged) instead of competing with the already-attached instance.
 *
 * @author mmlopez
 */
@JsModule("./fc-chat-assistant-movement.js")
@JsModule("./fc-chat-assistant-resize.js")
@CssImport("./styles/fc-chat-assistant-style.css")
@Tag("animated-fab")
public class ChatAssistant<T extends Message> extends Div {

  protected Component fabIcon = createDefaultFabIcon();

  protected final Button fab = new Button();
  protected final Div unreadBadge = new Div();
  protected final Div fabWrapper = new Div(fab, unreadBadge);
  protected final Popover chatWindow = new Popover();
  protected final Div overlay = new Div();
  protected final VerticalLayout container = new VerticalLayout();
  // Shown in the window in place of the conversation, inside a wrapper of its own so that its
  // classes stay the caller's; null shows the conversation
  private Component windowContent;
  private final Div windowContentWrapper = new Div();
  // Shown in place of the messages, between the header and the footer, inside a wrapper of its own;
  // null shows the messages
  private Component bodyComponent;
  private final Div bodyWrapper = new Div();
  private final Set<WindowVariant> windowVariants = EnumSet.noneOf(WindowVariant.class);
  private ResizeIndicatorStyle resizeIndicatorStyle = ResizeIndicatorStyle.ARROW;
  // Whether the window covers the whole page, as the dialog of mobile mode
  private boolean maximized;
  private ChatPresentation presentation = ChatPresentation.FLOATING;
  // Holds the conversation in the assistant's own box while it shows inline
  private final Div inlineHost = new Div();
  private boolean inlineOpened;
  // The opened state listeners were last told, and whether the conversation is moving meanwhile
  private boolean notifiedOpened;
  private boolean placing;
  private boolean resizeIndicatorsOnHover;

  /** The resize handle directions, in creation order. */
  private static final List<String> RESIZER_DIRECTIONS =
      List.of(
          "top", "bottom", "right", "top-right", "bottom-right", "left", "top-left", "bottom-left");

  /** The eight resize handles keyed by direction (see {@link #RESIZER_DIRECTIONS}). */
  private final Map<String, Div> resizers = new LinkedHashMap<>();

  protected static final int DEFAULT_FAB_SIZE = 60;
  protected static final int DEFAULT_FAB_ICON_SIZE = 40;
  protected static final int DEFAULT_FAB_MARGIN = 25;
  /**
   * @deprecated the resize handles are sized with CSS now, by the custom properties {@code
   *     --fc-chat-assistant-resize-edge-size} and {@code --fc-chat-assistant-resize-corner-size}
   */
  @Deprecated(since = "5.3.0", forRemoval = true)
  protected static final int DEFAULT_RESIZER_SIZE = 25;

  /** @deprecated a handle keeps its size while dragged, as it captures the pointer */
  @Deprecated(since = "5.3.0", forRemoval = true)
  protected static final int DEFAULT_MAX_RESIZER_SIZE = 200;
  protected static final int DEFAULT_DRAG_SENSITIVITY = 25;

  private static final ChatAssistantMode DEFAULT_MODE = ChatAssistantMode.DESKTOP;
  private static final FabPosition DEFAULT_POSITION = FabPosition.BOTTOM_RIGHT;
  private static final boolean DEFAULT_FAB_ANCHORED_TO_VIEWPORT = true;
  private static final boolean DEFAULT_RESIZE_INDICATORS_VISIBLE = false;
  private static final boolean DEFAULT_WINDOW_RESIZABLE = true;
  private static final boolean DEFAULT_FAB_MOVABLE = true;
  private static final int DEFAULT_CONTENT_MIN_WIDTH = 150;
  private static final int DEFAULT_CONTENT_MIN_HEIGHT = 150;
  private static final int DEFAULT_FAB_SMALL_SIZE = 50;
  private static final int DEFAULT_FAB_LARGE_SIZE = 72;
  private static final int DEFAULT_MOBILE_BREAKPOINT = 768;
  // Keys whose code aria-keyshortcuts does not take, by the name it does
  private static final Map<String, String> PUNCTUATION_KEYS =
      Map.ofEntries(
          Map.entry(" ", "Space"),
          Map.entry("+", "Plus"),
          Map.entry("Slash", "/"),
          Map.entry("Backslash", "\\"),
          Map.entry("Comma", ","),
          Map.entry("Period", "."),
          Map.entry("Minus", "-"),
          Map.entry("Equal", "="),
          Map.entry("Semicolon", ";"),
          Map.entry("Quote", "'"),
          Map.entry("Backquote", "`"),
          Map.entry("BracketLeft", "["),
          Map.entry("BracketRight", "]"));
  // The modifiers an open shortcut can hold, in the order assistive technology is told them
  private static final List<KeyModifier> SHORTCUT_MODIFIERS =
      List.of(KeyModifier.CONTROL, KeyModifier.ALT, KeyModifier.SHIFT, KeyModifier.META);
  private static final String DEFAULT_POPOVER_TAG = "fc-chat-assistant-popover";
  private static final String DEFAULT_DIALOG_TAG = "fc-chat-assistant-dialog";
  private static final String DEFAULT_FAB_CLASS = "fc-chat-assistant-fab";
  private static final String DEFAULT_RESIZE_CLASS = "fc-chat-assistant-resize";
  private static final String DEFAULT_UNREAD_BADGE_CLASS = "fc-chat-assistant-unread-badge";
  private static final String FAB_MESSAGE_CLASS = "fc-chat-assistant-fab-message";
  private static final String FAB_MENU_CLASS = "fc-chat-assistant-fab-menu";
  private static final String CONTAINER_CLASS = "fc-chat-assistant-container";
  private static final String WINDOW_CONTENT_CLASS = "fc-chat-assistant-window-content";
  private static final String WINDOW_CONTENT_ATTRIBUTE = "window-content";
  private static final String DEFAULT_FAB_MENU_LABEL = "Actions";
  private static final String DEFAULT_FAB_MESSAGE_CLOSE_LABEL = "Close";
  private static final String DEFAULT_MESSAGE_INPUT_CLASS = "fc-chat-assistant-message-input";
  private static final String RESIZE_INDICATOR_VISIBLE_CLASS = "fc-chat-assistant-resize-indicator-visible";
  private static final String WINDOW_CLASS = "fc-chat-assistant-window";
  private static final String BODY_CLASS = "fc-chat-assistant-body";
  private static final String NO_PADDING_THEME = "no-padding";
  private static final String MAXIMIZED_CLASS = "fc-chat-assistant-maximized";
  private static final String INLINE_CLASS = "fc-chat-assistant-inline";
  // Theme-agnostic token fallback chains (Lumo token, then Aura token, then a literal) so the badge
  // renders correctly under both the Lumo and Aura themes of Vaadin 25.
  private static final String DEFAULT_UNREAD_BADGE_BACKGROUND ="var(--lumo-warning-color, var(--aura-accent-color, #e07a00))";
  private static final String DEFAULT_UNREAD_BADGE_COLOR = "var(--lumo-warning-contrast-color, var(--aura-accent-contrast-color, #ffffff))";
  // Aura accent class that makes the badge yellow, with matching contrast text.
  private static final String UNREAD_BADGE_AURA_CLASS = "aura-accent-yellow";
  // Shared spacing/typography tokens used for the badge, with the same cross-theme fallback pattern.
  private static final String BADGE_FONT_SIZE = "var(--lumo-font-size-xs, var(--aura-font-size-s, 0.75rem))";
  private static final String BADGE_PADDING = "var(--lumo-space-xs, var(--vaadin-padding-xs, 0.25rem))";
  // Key under which the active ChatAssistant is tracked on its UI to enforce a single instance per UI.
  private static final String UI_INSTANCE_KEY = "fc-chat-assistant-ui-instance";
  // Custom CSS properties that carry the chat window size constraints to the resize frontend.
  private static final String CSS_WIDTH = "--fc-width";
  private static final String CSS_HEIGHT = "--fc-height";
  private static final String CSS_MIN_WIDTH = "--fc-min-width";
  private static final String CSS_MIN_HEIGHT = "--fc-min-height";
  private static final String CSS_MAX_WIDTH = "--fc-max-width";
  private static final String CSS_MAX_HEIGHT = "--fc-max-height";
  private static final Logger LOGGER = LoggerFactory.getLogger(ChatAssistant.class);

  /** Lazily loaded and cached data URI of the bundled chatbot SVG (see {@link #getDefaultFabIconSrc()}). */
  private static volatile String defaultFabIconSrc;

  private final Map<Integer, ScreenSizeListenerEntry> screenSizeListeners = new HashMap<>();
  private final Dialog mobileChatWindow = new Dialog();

  private final VirtualList<T> content = new VirtualList<>();
  private final List<T> messages = new ArrayList<>();

  private MessageInput messageInput;
  private ChatAssistantMode mode = DEFAULT_MODE;
  private Component headerComponent;
  private Component footerContainer;
  private FabPosition fabPosition = DEFAULT_POSITION;
  private Duration fabPositionMemory = Duration.ZERO;
  private Duration windowSizeMemory = Duration.ZERO;
  private FabVariant activeSizeVariant = null;
  private Span whoIsTyping;
  private Registration defaultSubmitListenerRegistration;
  private boolean resizable = DEFAULT_WINDOW_RESIZABLE;
  private boolean fabMovable = DEFAULT_FAB_MOVABLE;
  private boolean desktopFabMovablePreference = DEFAULT_FAB_MOVABLE;
  private boolean mobileModeSwitchingEnabled = false;
  private boolean fabAnchoredToViewport = DEFAULT_FAB_ANCHORED_TO_VIEWPORT;
  private boolean resizeIndicatorsVisible = DEFAULT_RESIZE_INDICATORS_VISIBLE;
  private int mobileBreakpoint = DEFAULT_MOBILE_BREAKPOINT;
  private int fabMargin = DEFAULT_FAB_MARGIN;
  private int fabSize = DEFAULT_FAB_SIZE;
  private int screenSizeKeySeq = 0;
  private int unreadMessages = 0;

  // A short message next to the FAB; its text opens the chat window, and its button dismisses it
  private final Div fabMessage = new Div();
  // The whole message but its close button activates it
  private final NativeButton fabMessageBody = new NativeButton();
  private final Div fabMessageAvatar = new Div();
  private final Span fabMessageText = new Span();
  private final Span fabMessageMeta = new Span();
  private final NativeButton fabMessageClose = new NativeButton("\u00d7");
  // The message on screen, or null
  private FabMessage currentFabMessage;
  // Tells the timeout of the message on screen from those of the messages it replaced
  private int fabMessageGeneration = 0;

  // The actions the FAB offers instead of opening the chat window, in a menu next to it
  private final Div fabMenu = new Div();
  private final List<FabAction> fabActions = new ArrayList<>();

  /**
   * Creates a ChatAssistant with the given initial messages, using the defaults for every other
   * setting. The messages are copied defensively: later changes to the supplied list are not
   * reflected, and the component's own updates do not leak back into it. Mutate the conversation
   * through {@link #sendMessage(Message)} rather than the supplied list.
   *
   * <p>To configure multiple aspects at construction time, prefer {@code ChatAssistant.builder()}.
   *
   * @param messages the initial messages
   * @param markdownEnabled flag to enable or disable markdown support
   */
  public ChatAssistant(List<T> messages, boolean markdownEnabled) {
    this(
        null,
        DEFAULT_WINDOW_RESIZABLE,
        DEFAULT_FAB_MOVABLE,
        null,
        DEFAULT_FAB_ANCHORED_TO_VIEWPORT,
        DEFAULT_RESIZE_INDICATORS_VISIBLE,
        markdownEnabled,
        messages,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  /**
   * Creates a ChatAssistant with no messages, using the defaults for every setting.
   *
   * <p>To configure multiple aspects at construction time, prefer {@code ChatAssistant.builder()}.
   */
  public ChatAssistant() {
    this(new ArrayList<>(), false);
  }

  /**
   * Creates a ChatAssistant with no messages, using the defaults for every other setting.
   *
   * <p>To configure multiple aspects at construction time, prefer {@code ChatAssistant.builder()}.
   *
   * @param markdownEnabled flag to enable or disable markdown support
   */
  public ChatAssistant(boolean markdownEnabled) {
    this(new ArrayList<>(), markdownEnabled);
  }

  /**
   * Builder constructor. Every configurable aspect is optional; when a value is {@code null} or
   * invalid it falls back to its corresponding default.
   *
   * @param fabIcon the FAB icon ({@code null} keeps the default chatbot icon)
   * @param resizable whether the chat window is resizable (default {@value
   *     #DEFAULT_WINDOW_RESIZABLE})
   * @param fabMovable whether the FAB can be dragged (default {@value #DEFAULT_FAB_MOVABLE})
   * @param mobileBreakpoint the maximum screen width in pixels below which mobile mode is activated
   *     automatically. Providing any non-null value <b>enables automatic switching</b> (disabled by
   *     default); {@code null} leaves it disabled, and {@code 0} enables switching but keeps the
   *     component in desktop mode at any width
   * @param fabAnchoredToViewport whether the FAB is anchored to the viewport ({@code true}, the
   *     default) or positioned within its container ({@code false}) (default {@value
   *     #DEFAULT_FAB_ANCHORED_TO_VIEWPORT})
   * @param resizeIndicatorsVisible whether the resize handles show a direction arrowhead (default
   *     {@value #DEFAULT_RESIZE_INDICATORS_VISIBLE})
   * @param markdownEnabled whether markdown is enabled in messages
   * @param messages the initial messages ({@code null} starts empty)
   * @param defaultFabPosition the FAB's initial corner (default {@link FabPosition#BOTTOM_RIGHT})
   * @param defaultFabMargin the FAB's margin to the viewport edges in pixels (default {@value
   *     #DEFAULT_FAB_MARGIN})
   * @param minWidth the chat window minimum width ({@code null} keeps the default)
   * @param minHeight the chat window minimum height ({@code null} keeps the default)
   * @param width the chat window's initial width as an absolute CSS length ({@code null} keeps the
   *     default)
   * @param height the chat window's initial height as an absolute CSS length ({@code null} keeps
   *     the default)
   * @param maxWidth the chat window maximum width ({@code null} keeps the default)
   * @param maxHeight the chat window maximum height ({@code null} keeps the default)
   * @param fabPositionMemory how long the FAB keeps a dragged position after the user leaves the
   *     page ({@code null} keeps it off, see {@link #setFabPositionMemory(Duration)})
   * @param windowSizeMemory how long the chat window keeps its last size after the user leaves the
   *     page ({@code null} keeps it off, see {@link #setWindowSizeMemory(Duration)})
   */
  @Builder
  private ChatAssistant(
      SvgIcon fabIcon,
      boolean resizable,
      boolean fabMovable,
      Integer mobileBreakpoint,
      boolean fabAnchoredToViewport,
      boolean resizeIndicatorsVisible,
      boolean markdownEnabled,
      List<T> messages,
      FabPosition defaultFabPosition,
      String defaultFabMargin,
      String minWidth,
      String minHeight,
      String width,
      String height,
      String maxWidth,
      String maxHeight,
      final Duration fabPositionMemory,
      final Duration windowSizeMemory) {
    if (messages != null) {
      this.messages.addAll(messages);
    }
    this.setUI(
        fabIcon,
        resizable,
        fabMovable,
        mobileBreakpoint,
        fabAnchoredToViewport,
        resizeIndicatorsVisible,
        defaultFabPosition,
        defaultFabMargin,
        minWidth,
        minHeight,
        width,
        height,
        maxWidth,
        maxHeight);
    this.initializeHeader();
    this.initializeFooter();
    this.initializeContent(markdownEnabled);
    this.initializeChatWindow();
    if (fabPositionMemory != null) {
      setFabPositionMemory(fabPositionMemory);
    }
    if (windowSizeMemory != null) {
      setWindowSizeMemory(windowSizeMemory);
    }
  }

  /** Seeds the builder defaults for the flags whose real default is not {@code false}. */
  public static class ChatAssistantBuilder<T extends Message> {
    private boolean resizable = DEFAULT_WINDOW_RESIZABLE;
    private boolean fabMovable = DEFAULT_FAB_MOVABLE;
    private boolean fabAnchoredToViewport = DEFAULT_FAB_ANCHORED_TO_VIEWPORT;
  }

  /**
   * Initializes the UI applying the given configuration. Any {@code null} or invalid value falls
   * back to its corresponding default.
   */
  private void setUI(
      SvgIcon fabIcon,
      boolean resizable,
      boolean fabMovable,
      Integer mobileBreakpoint,
      boolean fabAnchoredToViewport,
      boolean resizeIndicatorsVisible,
      FabPosition fabPosition,
      String fabMargin,
      String minWidth,
      String minHeight,
      String width,
      String height,
      String maxWidth,
      String maxHeight) {
    String fontSize = BADGE_FONT_SIZE;
    getStyle().setZIndex(1000);

    // The overlay fills the popover content part (which Vaadin clamps to the viewport); resizing
    // writes the desired size onto the popover content, never onto this Div, so it can't overflow.
    // The resize bounds live in custom properties read by the resize script (setting them here has
    // no layout effect on the 100% Div, avoiding any overflow).
    overlay
        .getStyle()
        .setDisplay(Display.FLEX)
        .setAlignItems(AlignItems.STRETCH)
        .set("flex", "1")
        .setMaxHeight("100%")
        .setBoxSizing(Style.BoxSizing.BORDER_BOX)
        // Allow the overlay to shrink below its content size so the message VirtualList scrolls
        // internally under the popover's viewport clamp instead of forcing the window taller.
        .setMinWidth("0")
        .setMinHeight("0")
        .set(CSS_MIN_WIDTH, DEFAULT_CONTENT_MIN_WIDTH + "px")
        .set(CSS_MIN_HEIGHT, DEFAULT_CONTENT_MIN_HEIGHT + "px");
    overlay.addClassName(WINDOW_CLASS);

    mobileChatWindow.setSizeFull();
    mobileChatWindow.setModal(false);
    mobileChatWindow.setDraggable(false);
    mobileChatWindow.setResizable(false);
    mobileChatWindow.addClassName(DEFAULT_DIALOG_TAG);
    // Escape, while maximized, brings the window back to its normal size rather than closing it
    mobileChatWindow.addDialogCloseActionListener(
        ev -> {
          if (maximized && !isMobile()) {
            applyMaximized(false, true);
          } else {
            close();
          }
        });
    // The dialog content is laid out on open; re-deliver the current size to each listener, matching
    // the desktop popover behavior (once-per-open initial delivery).
    mobileChatWindow.addOpenedChangeListener(
        ev -> {
          if (ev.isOpened()) {
            screenSizeListeners.keySet().forEach(this::applyScreenSizeListener);
          }
          fireOpenedChange(ev.isFromClient());
        });

    this.fabIcon = fabIcon != null ? fabIcon : createDefaultFabIcon();

    fab.getStyle().setBorderRadius("50%");
    fab.setIcon(this.fabIcon);
    fab.addClassName(DEFAULT_FAB_CLASS);
    fab.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

    fabWrapper
        .getStyle()
        .setDisplay(Style.Display.INLINE_FLEX)
        .setAlignItems(Style.AlignItems.CENTER)
        .setJustifyContent(Style.JustifyContent.CENTER)
        .setPosition(Style.Position.FIXED)
        // Kept below Vaadin overlays (z-index ~200, so the popover/dialog layer above) but above
        // page content, since an anchored FAB is portaled to document.body.
        .set("z-index", "100");

    // Apply the FAB diameter and icon size (the single sizing code path).
    setFabSize(DEFAULT_FAB_SIZE);

    unreadBadge.setText(String.valueOf(unreadMessages));
    unreadBadge.addClassNames(DEFAULT_UNREAD_BADGE_CLASS, UNREAD_BADGE_AURA_CLASS);
    unreadBadge
        .getStyle()
        .setTextAlign(Style.TextAlign.CENTER)
        .setPosition(Style.Position.ABSOLUTE)
        .setJustifyContent(Style.JustifyContent.CENTER)
        .setAlignItems(Style.AlignItems.CENTER)
        .setDisplay(Style.Display.FLEX)
        .setPadding(BADGE_PADDING)
        .setFontWeight(Style.FontWeight.BOLD)
        .setFontSize(fontSize)
        .setBorderRadius("50%")
        .setBackgroundColor(DEFAULT_UNREAD_BADGE_BACKGROUND)
        .setScale("0")
        .setMinHeight(fontSize)
        .setMinWidth(fontSize)
        .setHeight(fontSize)
        .setWidth(fontSize)
        .setMaxHeight(fontSize)
        .setMaxWidth(fontSize)
        .setTop("0")
        .setRight("0")
        .setColor(DEFAULT_UNREAD_BADGE_COLOR);

    initFabMessage();
    initFabMenu();

    chatWindow.add(overlay);
    chatWindow.setPosition(PopoverPosition.TOP);
    chatWindow.addClassName(DEFAULT_POPOVER_TAG);
    chatWindow.setTarget(fab);

    for (String direction : RESIZER_DIRECTIONS) {
      Div resizer = new Div();
      applyGenericResizerStyle(resizer, direction);
      applyResizerEdgeStyle(resizer, direction);
      resizers.put(direction, resizer);
      overlay.add(resizer);
    }
    overlay.add(container);

    this.fabPosition = fabPosition != null ? fabPosition : DEFAULT_POSITION;
    this.fabMargin = parseFabMargin(fabMargin);

    if (minWidth != null) {
      setWindowMinWidth(minWidth);
    }
    if (minHeight != null) {
      setWindowMinHeight(minHeight);
    }
    if (maxWidth != null) {
      setWindowMaxWidth(maxWidth);
    }
    if (maxHeight != null) {
      setWindowMaxHeight(maxHeight);
    }
    if (width != null) {
      setWindowWidth(width);
    }
    if (height != null) {
      setWindowHeight(height);
    }

    // A breakpoint enables automatic mobile switching; leaving it null keeps switching off.
    if (mobileBreakpoint != null) {
      this.mobileBreakpoint = Math.max(mobileBreakpoint, 0);
      this.mobileModeSwitchingEnabled = true;
    }

    setFabMovable(fabMovable);
    setWindowResizable(resizable);
    setFabAnchoredToViewport(fabAnchoredToViewport);
    setResizeIndicatorsVisible(resizeIndicatorsVisible);

    inlineHost.addClassName(INLINE_CLASS);
    inlineHost.setVisible(false);
    add(chatWindow, fabWrapper, mobileChatWindow, inlineHost);
  }

  /**
   * Parses the given margin value, falling back to {@value #DEFAULT_FAB_MARGIN} when null, negative
   * or invalid.
   */
  // Package-private (not private) so unit tests in this package can exercise the parsing fallbacks.
  int parseFabMargin(String fabMargin) {
    if (fabMargin == null) {
      return DEFAULT_FAB_MARGIN;
    }
    try {
      int margin = Integer.parseInt(fabMargin.trim().replace("px", ""));
      return margin >= 0 ? margin : DEFAULT_FAB_MARGIN;
    } catch (NumberFormatException e) {
      return DEFAULT_FAB_MARGIN;
    }
  }

  // Whether attaching hid this instance because another one was in the UI
  private boolean hiddenAsDuplicate;

  @Override
  public void setVisible(boolean visible) {
    hiddenAsDuplicate = false;
    super.setVisible(visible);
  }

  @Override
  protected void onAttach(AttachEvent attachEvent) {
    super.onAttach(attachEvent);
    UI ui = attachEvent.getUI();
    Object registered = ComponentUtil.getData(ui, UI_INSTANCE_KEY);
    // Reject a different instance (a second per UI is unsupported); allow this one to re-attach.
    if (registered != null && registered != this) {
      LOGGER.warn(
          "Another ChatAssistant is already attached to this UI; only one is supported per UI."
              + " This instance will stay inactive and hidden.");
      hiddenAsDuplicate = isVisible();
      super.setVisible(false);
      return;
    }
    // Shown again only if it was hidden as a second instance, not if its caller hid it
    if (hiddenAsDuplicate) {
      hiddenAsDuplicate = false;
      super.setVisible(true);
    }
    ComponentUtil.setData(ui, UI_INSTANCE_KEY, this);
    // Not set up with the FAB, which the browser may not have
    getElement().executeJs("window.fcChatAssistantShortcut(this);");
    getElement().executeJs("window.fcChatAssistantTitleCount(this);");
    addComponentRefreshedListener(
        "fc-chat-assistant-drag-listener",
        "window.fcChatAssistantMovement($0, $1, $2, $3, $4, $5);",
        this.getElement(),
        fabWrapper.getElement(),
        fab.getElement(),
        fabMargin,
        DEFAULT_DRAG_SENSITIVITY,
        fabPosition.name());

    addComponentRefreshedListener(
        "fc-chat-assistant-fab-aria",
        "window.fcChatAssistantFabAria($0, $1, $2, $3);",
        this.getElement(),
        fab.getElement(),
        fabMenu.getElement(),
        chatWindow.getElement());

    if (mobileModeSwitchingEnabled) {
      addComponentRefreshedListener(
          "fc-chat-assistant-mobile-listener",
          "window.fcChatAssistantMobileMode($0, $1);",
          this.getElement(),
          mobileBreakpoint);
    }
    // (Re)establish any screen-size observers registered before attach (and after a reattach). They
    // are also re-applied when the popover opens, since the overlay's content is rebuilt each time.
    screenSizeListeners.keySet().forEach(this::applyScreenSizeListener);
  }

  @Override
  protected void onDetach(DetachEvent detachEvent) {
    // The menu's client side goes with the page; a menu shown again starts it anew
    closeFabMenu();
    // Release the per-UI slot so the UI can be reused or a replacement instance attached. Only
    // clear it
    // when it still points at this instance, to avoid clobbering another instance's registration.
    UI ui = detachEvent.getUI();
    if (ComponentUtil.getData(ui, UI_INSTANCE_KEY) == this) {
      ComponentUtil.setData(ui, UI_INSTANCE_KEY, null);
    }
    super.onDetach(detachEvent);
  }

  /** Receives mobile mode changes from the client when the viewport crosses the breakpoint. */
  @ClientCallable
  protected void onMobileModeChange(boolean mobile) {
    if (mobileModeSwitchingEnabled) {
      setMode(mobile ? ChatAssistantMode.MOBILE : ChatAssistantMode.DESKTOP, true);
    }
  }

  /**
   * Receives chat-window size threshold crossings from the client and dispatches to the matching
   * listener.
   */
  @ClientCallable
  protected void onScreenSizeChange(int key, boolean matches) {
    ScreenSizeListenerEntry entry = screenSizeListeners.get(key);
    if (entry == null) {
      // The listener was removed between client setup and this callback; ignore.
      return;
    }
    entry.listener.onComponentEvent(
        new ScreenSizeEvent(this, true, entry.width, entry.height, matches));
  }

  /**
   * Toggles the chat window's opened state, or the menu of actions when the FAB offers some.
   * Called from the client on FAB click.
   */
  @ClientCallable
  protected void onClick() {
    // Inline, a shortcut shows or hides the conversation; there is no FAB to offer a menu
    if (presentation == ChatPresentation.INLINE) {
      setOpened(!isOpened());
    } else if (isOpened()) {
      close();
    } else if (isFabMenuOpened()) {
      closeFabMenu(true);
    } else if (!fabActions.isEmpty()) {
      openFabMenu(true);
    } else {
      open();
    }
  }

  private void initFabMenu() {
    fabMenu.addClassName(FAB_MENU_CLASS);
    fabMenu.getElement().setAttribute("role", "menu");
    fabMenu.getElement().setAttribute("aria-label", DEFAULT_FAB_MENU_LABEL);
    fabMenu.getElement().setAttribute("hidden", true);
    // The FAB names the menu it controls while it is shown
    fabMenu.setId(FAB_MENU_CLASS + "-" + UUID.randomUUID());
    fabWrapper.add(fabMenu);
    // A native button submits the form it sits in unless told otherwise
    fabMessageBody.getElement().setAttribute("type", "button");
    fabMessageClose.getElement().setAttribute("type", "button");
  }

  /**
   * Sets the accessible name of the menu of actions, which is "Actions" by default.
   *
   * @since 5.3.0
   * @param label the name
   */
  public void setFabMenuLabel(String label) {
    fabMenu.getElement().setAttribute("aria-label", Objects.requireNonNull(label));
  }

  /**
   * Adds a listener notified when the menu of actions opens or closes.
   *
   * @since 5.3.0
   * @param listener the listener to add
   * @return a registration for removing the listener
   */
  public Registration addFabMenuToggleListener(ComponentEventListener<FabMenuToggleEvent> listener) {
    return addListener(FabMenuToggleEvent.class, listener);
  }

  /**
   * Sets the actions the FAB offers: with some, clicking the FAB shows them in a menu next to it
   * instead of opening the chat window, which {@link #open()} still opens. Without any, which is
   * the default, the FAB opens the chat window.
   *
   * @since 5.3.0
   * @param actions the actions, in the order to show them
   */
  public void setFabActions(List<FabAction> actions) {
    // Copied first: the actions given may be those this returned, and none may be null
    final List<FabAction> replacement = List.copyOf(actions);
    closeFabMenu();
    fabActions.clear();
    fabActions.addAll(replacement);
    fabMenu.removeAll();
    fabActions.forEach(action -> fabMenu.add(createFabMenuItem(action)));
    // The FAB then opens the menu rather than the chat window, and says so to assistive technology
    fab.getElement().setAttribute("data-fab-menu", !fabActions.isEmpty());
  }

  /**
   * Returns the actions the FAB offers.
   *
   * @since 5.3.0
   */
  public List<FabAction> getFabActions() {
    return List.copyOf(fabActions);
  }

  private Component createFabMenuItem(FabAction action) {
    final NativeButton item = new NativeButton();
    item.addClassName(FAB_MENU_CLASS + "-item");
    item.getElement().setAttribute("role", "menuitem");
    item.getElement().setAttribute("type", "button");
    // Reached with the arrow keys, not with Tab
    item.getElement().setAttribute("tabindex", "-1");
    if (action.getIcon() != null) {
      final Div icon = new Div(action.getIcon());
      icon.addClassName(FAB_MENU_CLASS + "-icon");
      item.add(icon);
    }
    final Span text = new Span(action.getText());
    text.addClassName(FAB_MENU_CLASS + "-text");
    final Div label = new Div(text);
    if (action.getDescription() != null && !action.getDescription().isBlank()) {
      final Span description = new Span(action.getDescription());
      description.addClassName(FAB_MENU_CLASS + "-description");
      label.add(description);
    }
    item.add(label);
    item.addClickListener(ev -> {
      // A click that arrives after the menu closed, or for an action it no longer offers, does nothing
      if (!isFabMenuOpened() || !fabActions.contains(action)) {
        return;
      }
      closeFabMenu(ev.isFromClient());
      if (action.getOnClick() != null) {
        action.getOnClick().run();
      } else {
        open();
      }
    });
    return item;
  }

  /**
   * Shows the menu of the actions the FAB offers, which hides the message next to the FAB. The
   * menu goes away when an action is chosen, with Escape, by clicking elsewhere or the FAB again,
   * and when the chat window opens.
   *
   * @since 5.3.0
   * @return whether the menu is shown: not while the FAB offers no actions or the chat window is open
   */
  public boolean openFabMenu() {
    return openFabMenu(false);
  }

  private boolean openFabMenu(boolean fromClient) {
    if (fabActions.isEmpty() || isOpened()) {
      return false;
    }
    if (isFabMenuOpened()) {
      return true;
    }
    closeFabMessage(FabMessageClosedEvent.Reason.HIDDEN, false);
    fabMenu.getElement().removeAttribute("hidden");
    fireEvent(new FabMenuToggleEvent(this, fromClient, true));
    getElement()
        .executeJs(
            "window.fcChatAssistantFabMenu($0, $1, $2);",
            getElement(),
            fabWrapper.getElement(),
            fabMenu.getElement());
    return true;
  }

  /**
   * Hides the menu of the actions the FAB offers, if it is shown.
   *
   * @since 5.3.0
   */
  public void closeFabMenu() {
    closeFabMenu(false);
  }

  private void closeFabMenu(boolean fromClient) {
    if (isFabMenuOpened()) {
      fabMenu.getElement().setAttribute("hidden", true);
      // The focus was on the menu, which is gone: it goes back to the FAB, unless it moved on
      getElement().executeJs("window.fcChatAssistantFabMenuClosed?.($0, $1)",
          fabWrapper.getElement(), fabMenu.getElement());
      fireEvent(new FabMenuToggleEvent(this, fromClient, false));
    }
  }

  /**
   * Returns whether the menu of the actions the FAB offers is shown.
   *
   * @since 5.3.0
   */
  public boolean isFabMenuOpened() {
    return !fabMenu.getElement().hasAttribute("hidden");
  }

  /** Receives from the client that the user dismissed the menu of actions. */
  @ClientCallable
  protected void onFabMenuDismissed() {
    closeFabMenu(true);
  }

  private void initFabMessage() {
    fabMessage.addClassName(FAB_MESSAGE_CLASS);
    fabMessage.getElement().setAttribute("role", "status");
    fabMessage.getElement().setAttribute("hidden", true);
    fabMessageBody.addClassName(FAB_MESSAGE_CLASS + "-body");
    fabMessageAvatar.addClassName(FAB_MESSAGE_CLASS + "-avatar");
    fabMessageText.addClassName(FAB_MESSAGE_CLASS + "-text");
    fabMessageMeta.addClassName(FAB_MESSAGE_CLASS + "-meta");
    fabMessageClose.addClassName(FAB_MESSAGE_CLASS + "-close");
    fabMessageClose.getElement().setAttribute("aria-label", DEFAULT_FAB_MESSAGE_CLOSE_LABEL);
    fabMessageBody.add(
        fabMessageAvatar, new Div(fabMessageText, fabMessageMeta));
    fabMessage.add(fabMessageBody, fabMessageClose);
    fabMessageClose.addClickListener(
        ev -> closeFabMessage(FabMessageClosedEvent.Reason.DISMISSED, true));
    fabMessage
        .getElement()
        .addEventListener(
            "keydown", ev -> closeFabMessage(FabMessageClosedEvent.Reason.DISMISSED, true))
        .setFilter("event.key === 'Escape'");
    fabWrapper.add(fabMessage);
  }

  /**
   * Shows a short message next to the FAB, like a speech bubble, for the given time.
   *
   * @since 5.3.0
   * @param text the text of the message
   * @param duration how long the message stays on screen; must be positive
   * @return whether the message is shown
   * @see #showFabMessage(FabMessage)
   */
  public boolean showFabMessage(String text, Duration duration) {
    Objects.requireNonNull(duration, "The duration cannot be null");
    return showFabMessage(FabMessage.builder().text(text).duration(duration).build());
  }

  /**
   * Shows a short message next to the FAB, like a speech bubble: a greeting, or the preview of a
   * reply that arrived while the chat window was closed. Its time stops running while the pointer
   * or the keyboard focus is on it. Clicking it runs the action the message was built with, which
   * opens the chat window by default, and its close button or Escape dismisses it. A message
   * shown while another is on screen replaces it, and opening the chat window hides it. Nothing is
   * shown while the chat window or the {@link #openFabMenu() menu of actions} is open.
   *
   * @since 5.3.0
   * @param message the message
   * @return whether the message is shown
   */
  public boolean showFabMessage(FabMessage message) {
    Objects.requireNonNull(message, "The message cannot be null");
    if (isOpened() || isFabMenuOpened()) {
      return false;
    }
    closeFabMessage(FabMessageClosedEvent.Reason.HIDDEN, false);
    fabMessageText.setText(message.getText());
    final String meta = Stream.of(message.getSenderName(), message.getTimeLabel())
        .filter(part -> part != null && !part.isBlank())
        .collect(Collectors.joining(" \u00b7 "));
    fabMessageMeta.setText(meta);
    fabMessageMeta.setVisible(!meta.isEmpty());
    fabMessageAvatar.removeAll();
    if (message.getAvatar() != null) {
      fabMessageAvatar.add(message.getAvatar());
    }
    fabMessageAvatar.setVisible(message.getAvatar() != null);
    fabMessage.getElement().removeAttribute("hidden");
    currentFabMessage = message;
    getElement()
        .executeJs(
            "window.fcChatAssistantFabMessage($0, $1, $2, $3, $4);",
            getElement(),
            fabWrapper.getElement(),
            fabMessage.getElement(),
            (double) message.getDuration().toMillis(),
            fabMessageGeneration);
    return true;
  }

  /**
   * Hides the message shown next to the FAB, if any.
   *
   * @since 5.3.0
   */
  public void hideFabMessage() {
    closeFabMessage(FabMessageClosedEvent.Reason.HIDDEN, false);
  }

  /**
   * Returns whether a message is shown next to the FAB.
   *
   * @since 5.3.0
   */
  public boolean isFabMessageVisible() {
    return currentFabMessage != null;
  }

  /**
   * Sets the accessible label of the button that dismisses the message next to the FAB, which is
   * "Close" by default.
   *
   * @since 5.3.0
   * @param label the label
   */
  public void setFabMessageCloseLabel(String label) {
    fabMessageClose.getElement().setAttribute("aria-label", Objects.requireNonNull(label));
  }

  /**
   * Adds a listener notified when the message next to the FAB goes away, telling why.
   *
   * @since 5.3.0
   * @param listener the listener to add
   * @return a registration for removing the listener
   */
  public Registration addFabMessageClosedListener(
      ComponentEventListener<FabMessageClosedEvent> listener) {
    return addListener(FabMessageClosedEvent.class, listener);
  }

  private void closeFabMessage(FabMessageClosedEvent.Reason reason, boolean fromClient) {
    if (!isFabMessageVisible()) {
      return;
    }
    fabMessage.getElement().setAttribute("hidden", true);
    currentFabMessage = null;
    fabMessageGeneration++;
    fireEvent(new FabMessageClosedEvent(this, fromClient, reason));
  }

  /**
   * Receives from the client that the user clicked a message next to the FAB. A click on a message
   * that has since been replaced does nothing, so it never runs the action of another one.
   */
  @ClientCallable
  protected void onFabMessageActivated(int generation) {
    if (generation != fabMessageGeneration || currentFabMessage == null) {
      return;
    }
    final SerializableRunnable action = currentFabMessage.getOnClick();
    closeFabMessage(FabMessageClosedEvent.Reason.ACTIVATED, true);
    if (action != null) {
      action.run();
    } else {
      open();
    }
  }

  /** Receives from the client that the time of a message next to the FAB ran out. */
  @ClientCallable
  protected void onFabMessageTimeout(int generation) {
    if (generation == fabMessageGeneration) {
      closeFabMessage(FabMessageClosedEvent.Reason.TIMEOUT, true);
    }
  }

  /**
   * Fired when the menu of the actions the FAB offers opens or closes.
   *
   * @since 5.3.0
   */
  public static class FabMenuToggleEvent extends ComponentEvent<ChatAssistant<?>> {

    private final boolean opened;

    protected FabMenuToggleEvent(ChatAssistant<?> source, boolean fromClient, boolean opened) {
      super(source, fromClient);
      this.opened = opened;
    }

    /** Returns whether the menu opened, rather than closed. */
    public boolean isOpened() {
      return opened;
    }
  }

  /**
   * Event fired when the message next to the FAB goes away.
   *
   * @since 5.3.0
   */
  public static class FabMessageClosedEvent extends ComponentEvent<ChatAssistant<?>> {

    /** Why the message went away. */
    public enum Reason {
      /** Its time ran out. */
      TIMEOUT,
      /** The user dismissed it, with its close button or Escape. */
      DISMISSED,
      /** The user clicked it, which ran its action. */
      ACTIVATED,
      /** The chat window opened otherwise, such as from the FAB. */
      OPENED,
      /** The application hid it, or replaced it with another message. */
      HIDDEN
    }

    private final Reason reason;

    protected FabMessageClosedEvent(ChatAssistant<?> source, boolean fromClient, Reason reason) {
      super(source, fromClient);
      this.reason = reason;
    }

    /** Returns why the message went away. */
    public Reason getReason() {
      return reason;
    }
  }

  /** Applies common styles to the resizer elements based on the specified direction. */
  private void applyGenericResizerStyle(Div resizer, String direction) {
    // Sized and placed by fc-chat-assistant-style.css
    resizer.addClassName(DEFAULT_RESIZE_CLASS + "-handle");
    if (direction.contains("-")) {
      resizer.addClassName(DEFAULT_RESIZE_CLASS + "-corner");
    }
    setResizerClass(resizer, direction, DEFAULT_WINDOW_RESIZABLE);
    // A subtle arrowhead pointing in this resizer's drag direction. Hidden until the feature is
    // enabled (setResizeIndicatorsVisible) and only shown while the resizer is actually draggable
    // (the resize script toggles a class for that); see fc-chat-assistant-style.css.
    Div arrow = new Div();
    arrow.addClassName(DEFAULT_RESIZE_CLASS + "-arrow");
    arrow.addClassName(DEFAULT_RESIZE_CLASS + "-arrow-" + direction);
    resizer.add(arrow);
  }

  /** Names the edge(s) of a resize handle, which fc-chat-assistant-style.css places it against. */
  private void applyResizerEdgeStyle(Div resizer, String direction) {
    if (!RESIZER_DIRECTIONS.contains(direction)) {
      throw new IllegalArgumentException("Unknown resizer direction: " + direction);
    }
    resizer.getElement().setAttribute("edge", direction);
  }

  private void setResizerClass(Div resizer, String direction, boolean resizable) {
    String classname = DEFAULT_RESIZE_CLASS + "-" + direction;
    if (resizable && !resizer.getClassNames().contains(classname)) {
      resizer.addClassName(classname);
    } else if (!resizable && resizer.getClassNames().contains(classname)) {
      resizer.removeClassName(classname);
    }
  }

  /**
   * Runs the given JavaScript once per component instance, using a flag on the element to avoid
   * registering duplicate client-side listeners across refreshes.
   *
   * @param uniqueFlag a unique identifier for this registration
   * @param executable the JavaScript to execute
   * @param parameters parameters for the executable
   */
  protected void addComponentRefreshedListener(
      String uniqueFlag, String executable, Serializable... parameters) {
    this.getElement()
        .executeJs(
            String.format(
                """
            if(!this['%1$s']) { %2$s }
            if(!this['%1$s']) {
              this['%1$s'] = '%1$s';
            };
            """,
                uniqueFlag, executable),
            parameters);
  }

  /**
   * Creates the default chatbot icon. The SVG is read from the classpath and inlined as a data URI,
   * so it does not depend on a statically served path: it works both in the demo and when the
   * add-on is packaged as a jar, and (unlike a StreamResource) needs no UI/session, keeping the
   * icon serializable.
   */
  private static SvgIcon createDefaultFabIcon() {
    return new SvgIcon(getDefaultFabIconSrc());
  }

  /**
   * Returns the bundled chatbot data URI, loading it lazily on first use and caching the result.
   * Loading is deferred (not done in a static initializer) and degrades gracefully so that a missing
   * or unreadable icon resource cannot fail class initialization for callers that supply their own
   * FAB icon.
   */
  private static String getDefaultFabIconSrc() {
    String src = defaultFabIconSrc;
    if (src == null) {
      src = loadDefaultFabIconSrc();
      defaultFabIconSrc = src;
    }
    return src;
  }

  /**
   * Loads the bundled chatbot SVG from the classpath and encodes it as a data URI, returning an
   * empty string (no icon) if the resource is missing or cannot be read.
   */
  private static String loadDefaultFabIconSrc() {
    try (InputStream in =
        ChatAssistant.class.getResourceAsStream("/META-INF/resources/icons/chatbot.svg")) {
      if (in == null) {
        LOGGER.warn(
            "Default chatbot icon not found on the classpath"
                + " (/META-INF/resources/icons/chatbot.svg); the FAB will have no default icon.");
        return "";
      }
      byte[] svg = in.readAllBytes();
      return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg);
    } catch (IOException e) {
      LOGGER.warn("Could not load the default chatbot icon; the FAB will have no default icon.", e);
      return "";
    }
  }

  /**
   * Sets the icon for the floating action button. The icon's size is automatically adjusted to fit
   * within the current FAB size.
   *
   * @param icon the icon component, it cannot be null
   */
  public void setFabIcon(Component icon) {
    setFabIcon(icon, getFabIconSize());
  }

  /**
   * Sets the icon for the floating action button with a custom size. The size is capped at the
   * current FAB size.
   *
   * @param icon the icon component, it cannot be null
   * @param size the icon size in pixels, it must be greater than 0
   */
  public void setFabIcon(Component icon, int size) {
    Objects.requireNonNull(icon, "Icon cannot be null");
    if (size <= 0) {
      throw new IllegalArgumentException("Size must be greater than 0");
    }
    this.fabIcon = icon;
    fab.setIcon(icon);
    applyIconSize(icon, Math.min(size, fabSize));
  }

  /**
   * Sets the FAB diameter in pixels, scaling the icon to match. This is the single sizing entry
   * point; the theme-variant API uses it to apply the {@link FabVariant#SMALL}/{@link
   * FabVariant#LARGE} sizes.
   *
   * @param size the FAB diameter in pixels, it must be greater than 0
   */
  private void setFabSize(int size) {
    if (size <= 0) {
      throw new IllegalArgumentException("Size must be greater than 0");
    }
    this.fabSize = size;
    fab.getStyle()
        .setMinHeight(size + "px")
        .setMinWidth(size + "px")
        .setHeight(size + "px")
        .setWidth(size + "px")
        .setMaxHeight(size + "px")
        .setMaxWidth(size + "px");
    fabWrapper.getStyle().setHeight(size + "px").setWidth(size + "px");
    if (fabIcon != null) {
      applyIconSize(fabIcon, getFabIconSize());
    }
  }

  /** The icon size that fits the current FAB size (at least 1px so it is always a valid size). */
  private int getFabIconSize() {
    return Math.max(1, fabSize - 20);
  }

  /**
   * Pins a deterministic pixel size on the FAB icon, regardless of its concrete component type.
   * Both width/height and min/max are set so the size is exact: the default chatbot SVG declares an
   * intrinsic size and a {@code vaadin-icon} carries a Lumo {@code em}-based size, either of which
   * would otherwise leak through and make the rendered size depend on prior state.
   */
  private void applyIconSize(Component icon, int px) {
    icon.getStyle()
        .setWidth(px + "px")
        .setHeight(px + "px")
        .setMinWidth(px + "px")
        .setMinHeight(px + "px")
        .setMaxWidth(px + "px")
        .setMaxHeight(px + "px");
  }

  /**
   * Adds the given theme variants to the FAB. Color variants are applied to the underlying button
   * and accumulate; the size variants {@link FabVariant#SMALL} and {@link FabVariant#LARGE} instead
   * resize the FAB (and its icon) to a predefined diameter and are mutually exclusive, so if both
   * are added the last one wins.
   *
   * @since 5.1.0
   * @param variants the variants to add
   */
  public void addFabThemeVariants(FabVariant... variants) {
    for (FabVariant variant : variants) {
      if (variant == FabVariant.SMALL || variant == FabVariant.LARGE) {
        activeSizeVariant = variant;
        setFabSize(variant == FabVariant.LARGE ? DEFAULT_FAB_LARGE_SIZE : DEFAULT_FAB_SMALL_SIZE);
      } else {
        applyFabColorVariant(variant);
      }
    }
  }

  /**
   * Removes the given theme variants from the FAB. Removing the currently active size variant
   * ({@link FabVariant#SMALL}/{@link FabVariant#LARGE}) resets the FAB to its default size.
   *
   * @since 5.1.0
   * @param variants the variants to remove
   */
  public void removeFabThemeVariants(FabVariant... variants) {
    for (FabVariant variant : variants) {
      if (variant == FabVariant.SMALL || variant == FabVariant.LARGE) {
        if (variant == activeSizeVariant) {
          activeSizeVariant = null;
          setFabSize(DEFAULT_FAB_SIZE);
        }
      } else {
        removeFabColorVariant(variant);
      }
    }
  }

  private void applyFabColorVariant(FabVariant variant) {
    fab.addThemeVariants(variant.getButtonVariant());
    // Aura styles its accent colors via a CSS class rather than the theme attribute, so add it too
    // when present; the color then renders under both Lumo and Aura.
    if (variant.getAuraClass() != null) {
      fab.getElement().getClassList().add(variant.getAuraClass());
    }
  }

  private void removeFabColorVariant(FabVariant variant) {
    fab.removeThemeVariants(variant.getButtonVariant());
    if (variant.getAuraClass() != null) {
      fab.getElement().getClassList().remove(variant.getAuraClass());
    }
  }

  /** Sets the opened state of the chat window. If true, opens the window; if false, closes it. */
  public void setOpened(boolean opened) {
    if (opened) {
      open();
    } else {
      close();
    }
  }

  /** Opens the chat window, or shows the conversation in {@link ChatPresentation#INLINE}. */
  public void open() {
    closeFabMessage(FabMessageClosedEvent.Reason.OPENED, false);
    closeFabMenu();
    switch (surface()) {
      case DIALOG -> mobileChatWindow.open();
      case INLINE -> setInlineOpened(true);
      default -> chatWindow.open();
    }
  }

  /**
   * Closes the chat window, which then opens again at its normal size if it was maximized, or hides
   * the conversation in {@link ChatPresentation#INLINE}.
   */
  public void close() {
    switch (surface()) {
      case DIALOG -> mobileChatWindow.close();
      case INLINE -> setInlineOpened(false);
      default -> chatWindow.close();
    }
    if (maximized) {
      applyMaximized(false, false);
    }
  }

  /** Returns true if the chat window is opened, false otherwise. */
  public boolean isOpened() {
    return switch (surface()) {
      case DIALOG -> mobileChatWindow.isOpened();
      case INLINE -> inlineOpened;
      default -> chatWindow.isOpened();
    };
  }

  /**
   * Shows the conversation in a window that floats over the page, opened from the FAB, or inline,
   * in the assistant's own box: without the FAB, where the assistant's parent lays it out, such as
   * a side panel of the page. Inline, the conversation fills the box, so give the assistant a size
   * (for instance {@code setSizeFull()} in a sized parent); {@link #open()} and {@link #close()}
   * show and hide it, and it stays inline in mobile mode and when maximized. The opened state
   * carries over.
   *
   * @since 5.3.0
   * @param presentation where the conversation shows, not {@code null}
   */
  public void setPresentation(ChatPresentation presentation) {
    Objects.requireNonNull(presentation, "Presentation cannot be null");
    if (this.presentation == presentation) {
      return;
    }
    final boolean wasOpened = isOpened();
    this.presentation = presentation;
    final boolean inline = presentation == ChatPresentation.INLINE;
    getElement().setAttribute("presentation", presentation.name().toLowerCase(Locale.ROOT));
    fabWrapper.setVisible(!inline);
    if (inline) {
      closeFabMessage(FabMessageClosedEvent.Reason.OPENED, false);
      closeFabMenu();
    }
    updateContainerPadding();
    placeContainer(wasOpened);
  }

  /**
   * Returns where the conversation shows.
   *
   * @since 5.3.0
   * @see #setPresentation(ChatPresentation)
   */
  public ChatPresentation getPresentation() {
    return presentation;
  }

  /**
   * Adds a listener notified when the conversation is shown or hidden, whatever shows it: the
   * window, the full-screen dialog or the assistant itself inline. Moving the conversation from
   * one to another while it shows, as switching to mobile mode does, notifies nothing.
   *
   * @since 5.3.0
   * @param listener the listener to add
   * @return a registration for removing the listener
   */
  public Registration addOpenedChangeListener(ComponentEventListener<OpenedChangeEvent> listener) {
    return addListener(OpenedChangeEvent.class, listener);
  }

  /**
   * Fired when the conversation is shown or hidden.
   *
   * @since 5.3.0
   */
  public static class OpenedChangeEvent extends ComponentEvent<ChatAssistant<?>> {

    private final boolean opened;

    protected OpenedChangeEvent(ChatAssistant<?> source, boolean fromClient, boolean opened) {
      super(source, fromClient);
      this.opened = opened;
    }

    /** Returns whether the conversation shows now. */
    public boolean isOpened() {
      return opened;
    }
  }

  private void setInlineOpened(boolean opened) {
    showInline(opened);
    fireOpenedChange(false);
  }

  // Shows or hides the inline surface, which lays the conversation out anew each time it shows, as
  // the popover and the dialog do when they open
  private void showInline(boolean shown) {
    final boolean showing = shown && !inlineOpened;
    inlineOpened = shown;
    inlineHost.setVisible(shown);
    if (showing) {
      screenSizeListeners.keySet().forEach(this::applyScreenSizeListener);
    }
  }

  // Tells listeners about a change of the opened state, once a move between surfaces has settled
  private void fireOpenedChange(boolean fromClient) {
    if (placing) {
      return;
    }
    final boolean opened = isOpened();
    if (opened != notifiedOpened) {
      notifiedOpened = opened;
      fireEvent(new OpenedChangeEvent(this, fromClient, opened));
    }
  }

  /**
   * Shows the chat window over the whole page, or back at its normal size. The window keeps its
   * normal size, including one the user resized it to, for when it is restored; Escape restores
   * it, and closing the window does too, so that it opens at its normal size again. Maximizing a
   * closed window does not open it. In {@link ChatAssistantMode#MOBILE} mode the window covers the
   * page anyway.
   *
   * @since 5.3.0
   * @param maximized whether the window covers the whole page
   */
  public void setMaximized(boolean maximized) {
    applyMaximized(maximized, false);
  }

  /**
   * Returns whether the chat window covers the whole page because it was maximized.
   *
   * @since 5.3.0
   * @see #setMaximized(boolean)
   */
  public boolean isMaximized() {
    return maximized;
  }

  /**
   * Adds a listener notified when the chat window is maximized or restored.
   *
   * @since 5.3.0
   * @param listener the listener to add
   * @return a registration for removing the listener
   */
  public Registration addMaximizedChangedListener(
      ComponentEventListener<MaximizedChangedEvent> listener) {
    return addListener(MaximizedChangedEvent.class, listener);
  }

  /**
   * Fired when the chat window is maximized or restored.
   *
   * @since 5.3.0
   */
  public static class MaximizedChangedEvent extends ComponentEvent<ChatAssistant<?>> {

    private final boolean maximized;

    protected MaximizedChangedEvent(ChatAssistant<?> source, boolean fromClient, boolean maximized) {
      super(source, fromClient);
      this.maximized = maximized;
    }

    /** Returns whether the window covers the whole page now. */
    public boolean isMaximized() {
      return maximized;
    }
  }

  private void applyMaximized(boolean maximized, boolean fromClient) {
    if (this.maximized == maximized) {
      return;
    }
    final boolean wasOpened = isOpened();
    this.maximized = maximized;
    mobileChatWindow.setClassName(MAXIMIZED_CLASS, maximized);
    updateContainerPadding();
    placeContainer(wasOpened);
    fireEvent(new MaximizedChangedEvent(this, fromClient, maximized));
  }

  // What shows the conversation
  private enum Surface {
    POPOVER,
    DIALOG,
    INLINE
  }

  // Inline, the assistant shows the conversation itself; otherwise the full-screen dialog does in
  // mobile mode and while maximized, and the popover the rest of the time
  private Surface surface() {
    if (presentation == ChatPresentation.INLINE) {
      return Surface.INLINE;
    }
    return isMobile() || maximized ? Surface.DIALOG : Surface.POPOVER;
  }

  // The window shows as the full-screen dialog
  private boolean usesDialog() {
    return surface() == Surface.DIALOG;
  }

  private HasComponents holderOf(Surface surface) {
    return switch (surface) {
      case DIALOG -> mobileChatWindow;
      case INLINE -> inlineHost;
      default -> overlay;
    };
  }

  // Puts the conversation in the surface used now, open if it was open in the one it leaves
  private void placeContainer(boolean wasOpened) {
    final Surface target = surface();
    final HasComponents holder = holderOf(target);
    placing = true;
    try {
      if (container.getParent().orElse(null) != holder) {
        // Moving the messages resets their scroll, which the list does not notice
        content.getElement().executeJs("window.fcChatAssistantRestoreScroll(this)");
        container.getParent().ifPresent(parent -> ((HasComponents) parent).remove(container));
        holder.add(container);
      }
      // Only the surface used now may be open
      if (target != Surface.POPOVER) {
        chatWindow.close();
      }
      if (target != Surface.DIALOG) {
        mobileChatWindow.close();
      }
      if (target != Surface.INLINE) {
        showInline(false);
      }
      if (wasOpened && !isOpened()) {
        switch (target) {
          case DIALOG -> mobileChatWindow.open();
          case INLINE -> showInline(true);
          default -> chatWindow.open();
        }
      }
    } finally {
      placing = false;
    }
    fireOpenedChange(false);
  }

  /** Returns true if the component is currently in {@link ChatAssistantMode#MOBILE} mode. */
  private boolean isMobile() {
    return this.mode == ChatAssistantMode.MOBILE;
  }

  /**
   * Sets whether the chat window is resizable.
   *
   * @since 5.1.0
   * @param resizable whether the chat window can be resized
   */
  public void setWindowResizable(boolean resizable) {
    this.resizable = resizable;
    if (resizable) {
      overlay.getElement().setAttribute("resizable", true);
    } else {
      overlay.getElement().removeAttribute("resizable");
    }
    resizers.forEach((direction, resizer) -> setResizerClass(resizer, direction, resizable));
  }

  /**
   * Returns whether the chat window is resizable.
   *
   * @since 5.1.0
   * @return {@code true} if the chat window is resizable
   */
  public boolean isWindowResizable() {
    return resizable;
  }

  /**
   * Sets whether a small arrowhead is shown on each resize handle, pointing in that handle's resize
   * direction, to hint where the chat window can be dragged. The indicators are subtle, hidden by
   * default, and only shown on the handles that can currently be dragged given the window's position.
   *
   * @since 5.1.0
   * @param visible whether the resize direction indicators are visible
   */
  public void setResizeIndicatorsVisible(boolean visible) {
    this.resizeIndicatorsVisible = visible;
    overlay.getElement().getClassList().set(RESIZE_INDICATOR_VISIBLE_CLASS, visible);
  }

  /**
   * Sets how the resize handles are shown while their indicators are visible: as arrowheads, the
   * default, or as grips. Either can be restyled with the custom properties {@code
   * --fc-chat-assistant-resize-indicator-color}, {@code -size} and {@code -thickness}.
   *
   * @since 5.3.0
   * @param style how the handles are shown, not {@code null}
   * @see #setResizeIndicatorsVisible(boolean)
   */
  public void setResizeIndicatorStyle(ResizeIndicatorStyle style) {
    this.resizeIndicatorStyle = Objects.requireNonNull(style, "Style cannot be null");
    overlay.getElement().setAttribute("resize-indicator", style.name().toLowerCase(Locale.ROOT));
  }

  /**
   * Returns how the resize handles are shown while their indicators are visible.
   *
   * @since 5.3.0
   */
  public ResizeIndicatorStyle getResizeIndicatorStyle() {
    return resizeIndicatorStyle;
  }

  /**
   * Sets whether the resize indicators show only while the pointer is over the window, rather than
   * always. Off by default.
   *
   * @since 5.3.0
   * @param onHover whether the indicators show only while the pointer is over the window
   * @see #setResizeIndicatorsVisible(boolean)
   */
  public void setResizeIndicatorsOnHover(boolean onHover) {
    this.resizeIndicatorsOnHover = onHover;
    overlay.getElement().setAttribute("resize-indicator-on-hover", onHover);
  }

  /**
   * Returns whether the resize indicators show only while the pointer is over the window.
   *
   * @since 5.3.0
   */
  public boolean isResizeIndicatorsOnHover() {
    return resizeIndicatorsOnHover;
  }

  /**
   * Adds theme variants to the chat window.
   *
   * @since 5.3.0
   * @param variants the variants to add
   */
  public void addWindowThemeVariants(WindowVariant... variants) {
    windowVariants.addAll(Arrays.asList(variants));
    applyWindowVariants();
  }

  /**
   * Removes theme variants from the chat window.
   *
   * @since 5.3.0
   * @param variants the variants to remove
   */
  public void removeWindowThemeVariants(WindowVariant... variants) {
    Arrays.asList(variants).forEach(windowVariants::remove);
    applyWindowVariants();
  }

  /**
   * Returns whether the chat window has the given theme variant.
   *
   * @since 5.3.0
   */
  public boolean hasWindowThemeVariant(WindowVariant variant) {
    return windowVariants.contains(variant);
  }

  private void applyWindowVariants() {
    final boolean noPadding = windowVariants.contains(WindowVariant.NO_PADDING);
    chatWindow.getElement().getThemeList().set(NO_PADDING_THEME, noPadding);
    mobileChatWindow.getElement().getThemeList().set(NO_PADDING_THEME, noPadding);
    updateContainerPadding();
  }

  // The conversation is padded in the popover, unless the window takes no padding; the dialog has
  // padding of its own
  private void updateContainerPadding() {
    container.setPadding(!usesDialog() && !windowVariants.contains(WindowVariant.NO_PADDING));
  }

  /**
   * Returns true if the resize direction indicators are visible, false otherwise.
   *
   * @since 5.1.0
   */
  public boolean isResizeIndicatorsVisible() {
    return resizeIndicatorsVisible;
  }

  /**
   * Sets whether the FAB is movable. In {@link ChatAssistantMode#DESKTOP} mode this also becomes
   * the preference restored when returning from {@link ChatAssistantMode#MOBILE} mode (which always
   * forces the FAB non-movable). Has no effect while the FAB is not anchored to the viewport (see
   * {@link #setFabAnchoredToViewport(boolean)}), since a container-positioned FAB is never draggable.
   *
   * @since 5.1.0
   * @param movable whether the FAB can be dragged
   */
  public void setFabMovable(boolean movable) {
    this.fabMovable = movable;
    // Remember the user's choice as the desktop preference, but not the value forced in mobile mode.
    if (!isMobile()) {
      this.desktopFabMovablePreference = movable;
    }
    if (movable) {
      fab.getElement().setAttribute("movable", true);
    } else {
      fab.getElement().removeAttribute("movable");
    }
  }

  /**
   * Returns whether the FAB is currently movable. Only a FAB anchored to the viewport can be moved,
   * and the FAB is not movable by default while in {@link ChatAssistantMode#MOBILE} mode.
   *
   * @since 5.1.0
   * @return {@code true} if the FAB is currently movable
   */
  public boolean isFabMovable() {
    return fabMovable && fabAnchoredToViewport;
  }

  /**
   * Sets whether the FAB is anchored to the viewport. When {@code true} (the default) the FAB
   * floats over the viewport; when {@code false} it is positioned within its container, so it can
   * be placed inside a bounded element. A FAB that is not anchored to the viewport is not movable.
   *
   * @since 5.1.0
   */
  public void setFabAnchoredToViewport(boolean anchoredToViewport) {
    this.fabAnchoredToViewport = anchoredToViewport;
    fabWrapper.getStyle().setPosition(anchoredToViewport ? Position.FIXED : Position.ABSOLUTE);
    if (anchoredToViewport) {
      fab.getElement().setAttribute("anchored", true);
    } else {
      fab.getElement().removeAttribute("anchored");
    }
    // An anchored FAB is lifted to document.body so its position:fixed clears any ancestor
    // containing block (a transformed/filtered container traps a fixed descendant otherwise),
    // except inside a shadow root, where it stays to keep its scoped styles; un-anchoring returns
    // it to its container. Idempotent with the portal done at movement init.
    fabWrapper
        .getElement()
        .executeJs(
            "window.fcChatAssistantPortalFab && window.fcChatAssistantPortalFab(this, $0)",
            anchoredToViewport);
  }

  /**
   * Returns true if the FAB is anchored to the viewport, false if positioned within its container.
   *
   * @since 5.1.0
   */
  public boolean isFabAnchoredToViewport() {
    return fabAnchoredToViewport;
  }

  /**
   * Moves the FAB to the given corner. This also becomes the position the FAB returns to when
   * {@link #resetFabPosition()} is called.
   *
   * @since 5.1.0
   * @param fabPosition the corner to move the FAB to, it cannot be null
   */
  public void setFabPosition(FabPosition fabPosition) {
    Objects.requireNonNull(fabPosition, "Position cannot be null");
    this.fabPosition = fabPosition;
    resetFabPosition();
  }

  /**
   * Makes the FAB keep the position the user dragged it to across page loads, as long as the user
   * comes back within the given time after leaving the page. The position is kept per browser tab,
   * in its session storage, as a proportion of the room the FAB can move in, so it survives a
   * different window size. Only a movable FAB anchored to the viewport restores it.
   * {@link #resetFabPosition()}, {@link #setFabPosition(FabPosition)} and switching between
   * desktop and mobile mode forget it once the FAB is on the page; configuring the corner or the
   * mode before the assistant is attached does not, so a view can set them up on every load.
   *
   * <p>Assistants on the same origin share the saved position unless they have different ids, so
   * set the id before the assistant is attached. The timeout has millisecond precision.
   * {@link Duration#ZERO}, the default, turns the memory off; a position saved earlier is then
   * ignored.
   *
   * @since 5.2.0
   * @param timeout how long the position outlives the page; not {@code null}, not negative and,
   *     unless zero, at least one millisecond
   * @throws IllegalArgumentException if the timeout is negative or under one millisecond
   * @throws ArithmeticException if the timeout does not fit in a {@code long} of milliseconds
   */
  public void setFabPositionMemory(final Duration timeout) {
    setMemoryAttribute(fab, "position-memory", timeout);
    this.fabPositionMemory = timeout;
  }

  // Tells the client how long a memory lasts, in milliseconds; no attribute turns it off
  private static void setMemoryAttribute(
      final Component component, final String attribute, final Duration timeout) {
    Objects.requireNonNull(timeout, "Timeout cannot be null");
    if (timeout.isNegative()) {
      throw new IllegalArgumentException("Timeout cannot be negative");
    }
    final long millis = timeout.toMillis();
    if (millis == 0 && !timeout.isZero()) {
      throw new IllegalArgumentException("Timeout cannot be under one millisecond");
    }
    if (millis == 0) {
      component.getElement().removeAttribute(attribute);
    } else {
      component.getElement().setAttribute(attribute, String.valueOf(millis));
    }
  }

  /**
   * Makes the chat window keep the last size it had across page loads, as long as the user comes
   * back within the given time after leaving the page. The size is the one the user resized the
   * window to, or the last one set with {@link #setWindowWidth(String)} or
   * {@link #setWindowHeight(String)} after the assistant was attached; sizes set before, which a
   * view sets up on every load, do not replace it. The size is kept in the browser's local
   * storage, so other tabs on the same origin open with it too. It applies to the window in
   * desktop mode only.
   *
   * <p>Assistants on the same origin share the saved size unless they have different ids, so set
   * the id before the assistant is attached. The timeout has millisecond precision.
   * {@link Duration#ZERO}, the default, turns the memory off; a size saved earlier is then ignored.
   *
   * @since 5.3.0
   * @param timeout how long the size outlives the page; not {@code null}, not negative and, unless
   *     zero, at least one millisecond
   * @throws IllegalArgumentException if the timeout is negative or under one millisecond
   * @throws ArithmeticException if the timeout does not fit in a {@code long} of milliseconds
   */
  public void setWindowSizeMemory(final Duration timeout) {
    setMemoryAttribute(this, "size-memory", timeout);
    this.windowSizeMemory = timeout;
  }

  /**
   * Returns how long the chat window keeps its last size after the user leaves the page.
   *
   * @since 5.3.0
   * @see #setWindowSizeMemory(Duration)
   */
  public Duration getWindowSizeMemory() {
    return windowSizeMemory;
  }

  /**
   * Returns how long the FAB keeps a dragged position after the user leaves the page.
   *
   * @since 5.2.0
   * @see #setFabPositionMemory(Duration)
   */
  public Duration getFabPositionMemory() {
    return fabPositionMemory;
  }

  /**
   * Returns the FAB's configured corner.
   *
   * @since 5.1.0
   */
  public FabPosition getFabPosition() {
    return fabPosition;
  }

  /**
   * Opens and closes the chat window with a key combination pressed anywhere on the page, as a
   * click on the FAB does: while the FAB offers a menu of actions, the combination opens the menu
   * instead. The combination matches when the key and exactly the given modifiers are pressed,
   * and does nothing while the assistant is hidden. The FAB tells assistive technology about it.
   *
   * <p>There is no shortcut by default. Choose a combination that neither the browser nor the page
   * uses; a letter with {@link KeyModifier#ALT} and {@link KeyModifier#SHIFT} is usually free. The
   * combination needs {@link KeyModifier#CONTROL}, {@link KeyModifier#ALT} or {@link
   * KeyModifier#META}, as a key alone or with Shift types text. A letter is matched by its place on
   * the keyboard, so the combination also works where the modifiers change the character a key
   * types; a key pressed with AltGr or while an input method composes text does not match.
   *
   * @since 5.3.0
   * @param key the key of the combination, not a modifier, or {@code null} for no shortcut
   * @param modifiers the modifiers of the combination: {@link KeyModifier#ALT}, {@link
   *     KeyModifier#CONTROL}, {@link KeyModifier#SHIFT} or {@link KeyModifier#META}
   * @throws IllegalArgumentException if the key is a modifier, a modifier is not one of those, or
   *     none of Control, Alt and Meta is given
   */
  public void setOpenShortcut(final Key key, final KeyModifier... modifiers) {
    final Element element = fab.getElement();
    if (key == null) {
      getElement().removeAttribute("open-shortcut");
      element.removeAttribute("aria-keyshortcuts");
      return;
    }
    final List<KeyModifier> given = Arrays.asList(modifiers);
    given.stream()
        .filter(modifier -> !SHORTCUT_MODIFIERS.contains(modifier))
        .findAny()
        .ifPresent(
            modifier -> {
              throw new IllegalArgumentException("Unsupported modifier: " + modifier);
            });
    if (!given.contains(KeyModifier.CONTROL)
        && !given.contains(KeyModifier.ALT)
        && !given.contains(KeyModifier.META)) {
      throw new IllegalArgumentException("The shortcut needs Control, Alt or Meta");
    }
    if (Arrays.stream(KeyModifier.values())
        .anyMatch(modifier -> modifier.getKeys().stream().anyMatch(key.getKeys()::contains))) {
      throw new IllegalArgumentException("The key of the shortcut cannot be a modifier: " + key);
    }
    final List<String> names =
        SHORTCUT_MODIFIERS.stream()
            .filter(given::contains)
            .map(modifier -> modifier.getKeys().get(0))
            .collect(Collectors.toList());
    getElement().setAttribute(
        "open-shortcut",
        "{\"keys\":" + toJsonArray(key.getKeys()) + ",\"modifiers\":" + toJsonArray(names) + "}");
    final List<String> combination = new ArrayList<>(names);
    combination.add(describeKey(key.getKeys().get(0)));
    element.setAttribute("aria-keyshortcuts", String.join("+", combination));
  }

  // A key as aria-keyshortcuts names it: by the character it types, or its name where the
  // character would be read as part of the syntax
  private static String describeKey(final String key) {
    if (key.matches("Key[A-Z]")) {
      return key.substring(3);
    }
    if (key.matches("Digit[0-9]")) {
      return key.substring(5);
    }
    return PUNCTUATION_KEYS.getOrDefault(key, key);
  }

  private static String toJsonArray(final Collection<String> values) {
    return values.stream()
        .map(
            value -> {
              final StringBuilder quoted = new StringBuilder("\"");
              for (final char c : value.toCharArray()) {
                if (c == '"' || c == '\\') {
                  quoted.append('\\').append(c);
                } else if (c < 0x20) {
                  quoted.append(String.format("\\u%04x", (int) c));
                } else {
                  quoted.append(c);
                }
              }
              return quoted.append('"').toString();
            })
        .collect(Collectors.joining(",", "[", "]"));
  }

  /**
   * Moves the FAB back to its configured corner.
   *
   * @since 5.1.0
   */
  public void resetFabPosition() {
    this.getElement()
        .executeJs(
            "window.fcChatAssistantResetPosition($0, $1, $2);",
            fabWrapper.getElement(),
            fabMargin,
            fabPosition.name());
  }

  /**
   * Sets the chat window minimum width, the lower bound enforced while resizing.
   *
   * @param minWidth the minimum width as a CSS length (e.g. "150px")
   */
  public void setWindowMinWidth(String minWidth) {
    this.overlay.getStyle().set(CSS_MIN_WIDTH, minWidth);
    applyWindowConstraints();
  }

  /**
   * Sets the chat window minimum width, the lower bound enforced while resizing.
   *
   * @since 5.1.0
   * @param minWidth the minimum width in px (e.g. 150)
   */
  public void setWindowMinWidth(int minWidth) {
    this.overlay.getStyle().set(CSS_MIN_WIDTH, minWidth + "px");
    applyWindowConstraints();
  }

  /**
   * Sets the chat window minimum height, the lower bound enforced while resizing.
   *
   * @since 5.1.0
   * @param minHeight the minimum height in px (e.g. 150)
   */
  public void setWindowMinHeight(int minHeight) {
    this.overlay.getStyle().set(CSS_MIN_HEIGHT, minHeight + "px");
    applyWindowConstraints();
  }

  /**
   * Sets the chat window minimum height, the lower bound enforced while resizing.
   *
   * @param minHeight the minimum height as a CSS length (e.g. "150px")
   */
  public void setWindowMinHeight(String minHeight) {
    this.overlay.getStyle().set(CSS_MIN_HEIGHT, minHeight);
    applyWindowConstraints();
  }

  /**
   * Sets the chat window maximum width, the upper bound enforced while resizing.
   *
   * @param maxWidth the maximum width as a CSS length
   */
  public void setWindowMaxWidth(String maxWidth) {
    this.overlay.getStyle().set(CSS_MAX_WIDTH, maxWidth);
    applyWindowConstraints();
  }

  /**
   * Sets the chat window maximum width, the upper bound enforced while resizing.
   *
   * @since 5.1.0
   * @param maxWidth the maximum width in px (e.g. 150)
   */
  public void setWindowMaxWidth(int maxWidth) {
    this.overlay.getStyle().set(CSS_MAX_WIDTH, maxWidth + "px");
    applyWindowConstraints();
  }

  /**
   * Sets the chat window maximum height, the upper bound enforced while resizing.
   *
   * @param maxHeight the maximum height as a CSS length
   */
  public void setWindowMaxHeight(String maxHeight) {
    this.overlay.getStyle().set(CSS_MAX_HEIGHT, maxHeight);
    applyWindowConstraints();
  }

  /**
   * Sets the chat window maximum height, the upper bound enforced while resizing.
   *
   * @since 5.1.0
   * @param maxHeight the maximum height in px (e.g. 150)
   */
  public void setWindowMaxHeight(int maxHeight) {
    this.overlay.getStyle().set(CSS_MAX_HEIGHT, maxHeight + "px");
    applyWindowConstraints();
  }

  /**
   * Sets the chat window's height. Set after the assistant is attached, it replaces the height
   * the user gave the window by resizing it. Prefer absolute or viewport-relative units (e.g.
   * "400px", "60vh"); a percentage resolves against the popover, not the viewport, and may not
   * behave as expected.
   *
   * @param height the height as a CSS length
   */
  public void setWindowHeight(String height) {
    applyWindowSize("height", height);
  }

  /**
   * Sets the chat window's height. Set after the assistant is attached, it replaces the height
   * the user gave the window by resizing it. Use absolute units (e.g. 400).
   *
   * @since 5.1.0
   * @param height the height in px (e.g. 400)
   */
  public void setWindowHeight(int height) {
    applyWindowSize("height", height + "px");
  }

  /**
   * Sets the chat window's width. Set after the assistant is attached, it replaces the width
   * the user gave the window by resizing it. Prefer absolute or viewport-relative units (e.g.
   * "400px", "40vw"); a percentage resolves against the popover, not the viewport, and may not
   * behave as expected.
   *
   * @param width the width as a CSS length
   */
  public void setWindowWidth(String width) {
    applyWindowSize("width", width);
  }

  /**
   * Sets the chat window's width. Set after the assistant is attached, it replaces the width
   * the user gave the window by resizing it. Use absolute units (e.g. 400).
   *
   * @since 5.1.0
   * @param width the width in px (e.g. 400)
   */
  public void setWindowWidth(int width) {
    applyWindowSize("width", width + "px");
  }

  /** Sizes the popover content part (works on Vaadin 24 and 25). */
  private void applyWindowSize(String dimension, String value) {
    if (value == null) {
      return;
    }
    // Persist the desired size on the durable overlay Div (as a custom property that survives
    // close/reopen); the actual content part is sized by applyWindowConstraints on open.
    final String property = "height".equals(dimension) ? CSS_HEIGHT : CSS_WIDTH;
    overlay.getStyle().set(property, value);
    if (isAttached()) {
      // The user may have resized the window since, which the server does not know about, so the
      // size goes to the client even when it did not change here
      getElement()
          .executeJs(
              "window.fcChatAssistantSetWindowSize($0, $1, $2, $3, $4, $5);",
              overlay,
              property,
              value,
              DEFAULT_POPOVER_TAG,
              chatWindow.isOpened(),
              getElement());
    } else {
      applyWindowConstraints();
    }
  }

  /**
   * Re-applies the configured size and min/max bounds to the popover content part, reading them from
   * the {@code --fc-*} custom properties on the durable overlay Div. Only pushes to the client while
   * the popover is open; when it is closed the properties are applied on the next open (see the
   * open listener in {@link #initializeChatWindow()}), so calling this at construction time does not
   * spin a client-side poll against a content part that does not exist yet.
   */
  private void applyWindowConstraints() {
    if (!chatWindow.isOpened()) {
      return;
    }
    this.getElement()
        .executeJs("window.fcChatAssistantApplyConstraints($0, $1);", overlay, DEFAULT_POPOVER_TAG);
  }

  protected void initializeHeader() {
    Icon minimize = VaadinIcon.CLOSE.create();
    minimize.addClickListener((ev) -> onClick());
    Span title = new Span("Chat Assistant");
    title.setWidthFull();
    HorizontalLayout header = new HorizontalLayout(title, minimize);
    header.setWidthFull();
    this.headerComponent = header;
  }

  @SuppressWarnings("unchecked")
  protected void initializeFooter() {
    this.messageInput = new MessageInput();
    this.messageInput.addClassName(DEFAULT_MESSAGE_INPUT_CLASS);
    this.messageInput.getStyle().set("width", "100%");

    this.defaultSubmitListenerRegistration =
        this.messageInput.addSubmitListener(
            (se) ->
                this.sendMessage(
                    (T)
                        Message.builder()
                            .messageTime(LocalDateTime.now())
                            .name("User")
                            .content(se.getValue())
                            .build()));
    this.whoIsTyping = new Span();
    this.whoIsTyping.setClassName("chat-assistant-who-is-typing");
    this.whoIsTyping.setVisible(false);

    VerticalLayout footer = new VerticalLayout(this.whoIsTyping, this.messageInput);
    footer.setWidthFull();
    footer.setSpacing(false);
    footer.setMargin(false);
    footer.setPadding(false);

    this.footerContainer = footer;
  }

  @SuppressWarnings("unchecked")
  protected void initializeContent(boolean markdownEnabled) {
    this.content.setRenderer(
        new ComponentRenderer<>(
            message -> new ChatMessage<>(message, markdownEnabled),
            (component, message) -> {
              ((ChatMessage<T>) component).setMessage(message);
              return component;
            }));
    this.content.setItems(this.messages);
    // Remembers where the messages are scrolled to, for when the window moves them elsewhere
    this.content.getElement().executeJs("window.fcChatAssistantTrackScroll(this)");
    // Allow the content to shrink below its intrinsic size so the popover clamp produces an internal
    // scroll instead of overflowing (the standard flexbox min-content fix).
    this.content.getStyle().set("flex", "1").setMinHeight("0");
    this.container.add(this.headerComponent, this.content, this.footerContainer);
    this.container.addClassName(CONTAINER_CLASS);
    updateContainerPadding();
    this.container.setMargin(false);
    this.container.setSpacing(false);
    this.container.setSizeFull();
    this.container
        .getStyle()
        .set("flex", "1")
        .setHeight(null)
        // Allow the column to shrink below its min-content height so the configured/min window
        // height wins and the message list scrolls internally instead of forcing the window taller.
        .set("min-height", "0")
        .setAlignItems(AlignItems.STRETCH)
        .setAlignSelf(AlignSelf.STRETCH);
  }

  protected void initializeChatWindow() {
    this.chatWindow.setOpenOnClick(false);
    this.chatWindow.setCloseOnOutsideClick(false);
    this.chatWindow.addOpenedChangeListener(
        ev -> {
          if (ev.isOpened()) {
            // The overlay (and its content part) is recreated on each open, so re-apply the last
            // size (the configured initial size or whatever the user resized to), stored on the
            // overlay Div.
            this.getElement()
                .executeJs(
                    "window.fcChatAssistantRestoreWindowSize($0, $1, $2);",
                    overlay,
                    DEFAULT_POPOVER_TAG,
                    getElement());
            // Re-establish the chat-window size observers against the freshly laid-out overlay and
            // re-deliver the current state for this open.
            screenSizeListeners.keySet().forEach(this::applyScreenSizeListener);
            resizers.forEach(
                (direction, resizer) ->
                    addComponentRefreshedListener(
                        "fc-chat-assistant-resize-" + direction + "-listener",
                        "window.fcChatAssistantResize($0, $1, $2, $3, $4, $5, '" + direction + "');",
                        this.getElement(),
                        resizer.getElement(),
                        overlay,
                        DEFAULT_POPOVER_TAG,
                        DEFAULT_RESIZER_SIZE,
                        DEFAULT_MAX_RESIZER_SIZE));
          }
          fireOpenedChange(ev.isFromClient());
        });
  }

  public void setDataProvider(DataProvider<T, ?> dataProvider) {
    this.content.setDataProvider(dataProvider);
  }

  /**
   * Uses the provided string as the text shown over the message input to indicate that someone is
   * typing.
   *
   * @param whoIsTyping string to be shown as an indication of someone typing
   */
  public void setWhoIsTyping(String whoIsTyping) {
    this.whoIsTyping.setText(whoIsTyping);
    this.whoIsTyping.setVisible(true);
  }

  /**
   * Returns the current text shown over the message input to indicate that someone is typing.
   *
   * @return the current text or null if not configured
   */
  public String getWhoIsTyping() {
    return whoIsTyping.getText();
  }

  /** Clears the text shown over the message input to indicate that someone is typing. */
  public void clearWhoIsTyping() {
    this.whoIsTyping.setText(null);
    this.whoIsTyping.setVisible(false);
  }

  /**
   * Sets the SubmitListener that will be notified when the user submits a message on the underlying
   * messageInput.
   *
   * @param listener the listener that will be notified when the SubmitEvent is fired
   * @return registration for removal of the listener
   */
  public Registration setSubmitListener(ComponentEventListener<MessageInput.SubmitEvent> listener) {
    if (this.defaultSubmitListenerRegistration != null) {
      this.defaultSubmitListenerRegistration.remove();
    }
    this.defaultSubmitListenerRegistration = this.messageInput.addSubmitListener(listener);
    return this.defaultSubmitListenerRegistration;
  }

  public void refreshContent() {
    this.content.getDataProvider().refreshAll();
    this.content.scrollToEnd();
  }

  /**
   * Sends a message programmatically to the component. Should not be used when a custom
   * DataProvider is used. Instead, just refresh the custom DataProvider.
   *
   * @param message the message to be sent programmatically
   */
  public void sendMessage(T message) {
    this.messages.add(message);
    refreshContent();
  }

  /**
   * Updates a previously entered message.
   *
   * @param message the message to be updated
   */
  public void updateMessage(T message) {
    this.content.getDataProvider().refreshItem(message);
  }

  /**
   * Shows or hides chat window.
   *
   * @param minimized true for hiding the chat window and false for displaying it
   * @deprecated use {@link #setOpened(boolean)} instead
   */
  @Deprecated(since = "5.0.0")
  public void setMinimized(boolean minimized) {
    if (minimized && isOpened()) {
      close();
    } else if (!minimized && !isOpened()) {
      open();
    }
  }

  /**
   * Returns the visibility of the chat window.
   *
   * @return true if the chat window is minimized false otherwise
   * @deprecated use {@link #isOpened()} instead
   */
  @Deprecated(since = "5.0.0")
  public boolean isMinimized() {
    return !isOpened();
  }

  /**
   * Allows changing the header of the chat window.
   *
   * @param component to be used as a replacement for the header
   */
  public void setHeaderComponent(Component component) {
    if (this.headerComponent != null) {
      this.container.remove(this.headerComponent);
    }

    component.addClassName("chat-header");
    this.headerComponent = component;
    this.container.addComponentAsFirst(this.headerComponent);
  }

  /** Returns the current component configured as the header of the chat window. */
  public Component getHeaderComponent() {
    return this.headerComponent;
  }

  /**
   * Allows changing the footer of the chat window.
   *
   * @param component to be used as a replacement for the footer, it cannot be null
   */
  public void setFooterComponent(Component component) {
    Objects.requireNonNull(component, "Component cannot be null");
    this.container.remove(this.footerContainer);
    this.footerContainer = component;
    this.container.add(this.footerContainer);
  }

  /**
   * Returns the current component configured as the footer of the chat window.
   *
   * @return component used as the footer of the chat window
   */
  public Component getFooterComponent() {
    return this.footerContainer;
  }

  /**
   * Shows a component in the chat window in place of the conversation, such as a home page that
   * offers the ways to get help; {@code null} shows the conversation again. The header, the messages
   * and the footer stay as they are while hidden, and the component fills the window without the
   * padding of the conversation, so it lays out its own.
   *
   * @param component the component to show, or {@code null} for the conversation
   * @throws IllegalArgumentException if the component is the header, the messages or the footer of
   *     the conversation
   * @since 5.3.0
   */
  public void setWindowContent(Component component) {
    if (component == windowContent) {
      return;
    }
    if (component != null && (component == headerComponent || component == footerContainer
        || component == content)) {
      throw new IllegalArgumentException("The conversation cannot be shown in place of itself");
    }
    windowContentWrapper.removeAll();
    windowContent = component;
    if (component == null) {
      container.remove(windowContentWrapper);
    } else {
      windowContentWrapper.add(component);
      if (windowContentWrapper.getParent().isEmpty()) {
        windowContentWrapper.addClassName(WINDOW_CONTENT_CLASS);
        container.add(windowContentWrapper);
      }
    }
    container.getElement().setAttribute(WINDOW_CONTENT_ATTRIBUTE, component != null);
  }

  /**
   * Returns the component shown in the chat window in place of the conversation.
   *
   * @return the component, or empty while the window shows the conversation
   * @since 5.3.0
   */
  public Optional<Component> getWindowContent() {
    return Optional.ofNullable(windowContent);
  }

  /**
   * Shows a component in place of the messages, between the header and the footer, such as the
   * details of what the conversation is about; {@code null} shows the messages again. The messages
   * keep their state while hidden. The component goes in a wrapper that fills the room between the
   * header and the footer and scrolls what does not fit.
   *
   * @param component the component to show, or {@code null} for the messages
   * @throws IllegalArgumentException if the component is the header or the footer
   * @since 5.3.0
   */
  public void setBodyComponent(Component component) {
    if (component == bodyComponent) {
      return;
    }
    if (component != null && (component == headerComponent || component == footerContainer)) {
      throw new IllegalArgumentException("The header or the footer cannot be the body");
    }
    bodyWrapper.removeAll();
    if (component == null) {
      container.replace(bodyWrapper, content);
    } else {
      bodyWrapper.add(component);
      if (bodyComponent == null) {
        bodyWrapper.addClassName(BODY_CLASS);
        container.replace(content, bodyWrapper);
        // Replacing copies the flex-grow of the messages, which grow through the flex shorthand
        container.setFlexGrow(1, bodyWrapper);
      }
    }
    bodyComponent = component;
  }

  /**
   * Returns the component shown in place of the messages.
   *
   * @return the component, or empty while the window shows the messages
   * @since 5.3.0
   */
  public Optional<Component> getBodyComponent() {
    return Optional.ofNullable(bodyComponent);
  }

  /**
   * Scrolls to the given position. Scrolls so that the element is shown at the start of the visible
   * area whenever possible.
   *
   * <p>If the index parameter exceeds current item set size the grid will scroll to the end.
   *
   * @param position zero based index of the item to scroll to in the current view.
   */
  public void scrollToIndex(int position) {
    this.content.scrollToIndex(position);
  }

  /** Scrolls to the first element. */
  public void scrollToStart() {
    this.content.scrollToStart();
  }

  /** Scrolls to the last element of the list. */
  public void scrollToEnd() {
    this.content.scrollToEnd();
  }

  /**
   * Allows changing the renderer used to display messages in the chat window.
   *
   * @param renderer the renderer to use for rendering {@link Message} objects, it cannot be null
   */
  public void setMessagesRenderer(Renderer<T> renderer) {
    Objects.requireNonNull(renderer, "Renderer cannot be null");
    this.content.setRenderer(renderer);
  }

  /**
   * Sets the avatar provider that will be used to create the avatar
   *
   * @param avatarProvider the avatar provider that will be used to create the avatar
   * @deprecated use {@link #setFabIcon(Component)} instead
   */
  @Deprecated(since = "5.0.0", forRemoval = true)
  public void setAvatarProvider(SerializableSupplier<Avatar> avatarProvider) {
    Objects.requireNonNull(avatarProvider, "Avatar provider cannot be null");
    Avatar avatar = avatarProvider.get();
    if (avatar == null) {
      throw new IllegalArgumentException("Avatar provider returned null");
    }
    setFabIcon(avatar);
  }

  /**
   * Returns the number of unread messages displayed in the chat assistant.
   *
   * @return the number of unread messages
   */
  public int getUnreadMessages() {
    return Math.max(unreadMessages, 0);
  }

  /**
   * Sets the number of unread messages shown on the FAB badge. The value is clamped to the
   * 0&ndash;99 range; the badge is hidden when it is 0.
   *
   * @param unreadMessages the number of unread messages to set
   */
  public void setUnreadMessages(int unreadMessages) {
    this.unreadMessages = unreadMessages >= 0 ? Math.min(unreadMessages, 99) : 0;
    unreadBadge.setText(String.valueOf(this.unreadMessages));
    getElement().setAttribute("unread", String.valueOf(this.unreadMessages));
    if (this.unreadMessages > 0) {
      unreadBadge.getStyle().setScale("1");
    } else {
      unreadBadge.getStyle().setScale("0");
    }
  }

  /**
   * Shows the number of unread messages in front of the page's title, as in "(3) Inbox", while
   * there are any and the assistant is visible, so that it can be seen from other tabs. The page
   * may change its title meanwhile; the count stays in front of the new one. Off by default.
   *
   * @since 5.3.0
   * @param shown whether the page's title shows the number of unread messages
   * @see #setUnreadMessages(int)
   */
  public void setUnreadCountInTitle(boolean shown) {
    getElement().setAttribute("unread-in-title", shown);
  }

  /**
   * Returns whether the page's title shows the number of unread messages.
   *
   * @since 5.3.0
   * @see #setUnreadCountInTitle(boolean)
   */
  public boolean isUnreadCountInTitle() {
    return getElement().hasAttribute("unread-in-title");
  }

  /**
   * Sets the background and text color of the unread badge. If null or empty, the default values
   * are used.
   *
   * @since 5.1.0
   * @param background the background color of the unread badge
   * @param color the text color of the unread badge
   */
  public void setUnreadBadgeColors(String background, String color) {
    if (background != null && !background.isBlank()) {
      unreadBadge.getStyle().set("background-color", background);
    } else {
      unreadBadge.getStyle().set("background-color", DEFAULT_UNREAD_BADGE_BACKGROUND);
    }
    if (color != null && !color.isBlank()) {
      unreadBadge.getStyle().set("color", color);
    } else {
      unreadBadge.getStyle().set("color", DEFAULT_UNREAD_BADGE_COLOR);
    }
  }

  /**
   * Sets the display mode programmatically. In {@link ChatAssistantMode#MOBILE} mode the chat
   * window opens as a full-screen dialog and the FAB is not movable (dragging would compete with
   * touch scrolling, and the full-screen dialog already covers the viewport); the desktop movable
   * preference is preserved and restored when switching back. In {@link ChatAssistantMode#DESKTOP}
   * mode the window opens as an anchored popover.
   *
   * <p>When automatic switching is enabled (see {@link #setMobileModeSwitchingEnabled(boolean)}),
   * this value may be overridden the next time the viewport crosses the configured breakpoint. To
   * keep full manual control, disable automatic switching first.
   *
   * @since 5.1.0
   * @param mode the mode to switch to, it cannot be null
   */
  public void setMode(ChatAssistantMode mode) {
    Objects.requireNonNull(mode, "Mode cannot be null");
    setMode(mode, false);
  }

  /**
   * Returns the current display mode.
   *
   * @since 5.1.0
   */
  public ChatAssistantMode getMode() {
    return mode;
  }

  /**
   * Applies the given mode, reconciling the active surface and open state, and fires a {@link
   * ModeChangedEvent} when the mode actually changes.
   *
   * @param mode the mode to switch to
   * @param fromClient whether the change originated from a client-side breakpoint crossing
   */
  protected void setMode(ChatAssistantMode mode, boolean fromClient) {
    if (this.mode == mode) {
      return;
    }
    boolean mobile = mode == ChatAssistantMode.MOBILE;
    // Capture the open state before switching so it can be carried over to the other surface.
    boolean wasOpened = isOpened();
    this.mode = mode;
    updateContainerPadding();
    // Mobile mode always disables dragging. The desktop preference is retained in
    // desktopFabMovablePreference (setFabMovable does not overwrite it while in mobile mode) and
    // restored when leaving mobile, so isFabMovable() honestly reports false here.
    setFabMovable(mobile ? false : this.desktopFabMovablePreference);
    // The surface left would otherwise stay open with no content; the open state moves along
    placeContainer(wasOpened);
    // Return the FAB to its configured corner; its dragged position is not meaningful across modes.
    resetFabPosition();
    fireEvent(new ModeChangedEvent(this, fromClient, this.mode));
  }

  /**
   * Sets the mobile mode programmatically. Convenience wrapper over {@link
   * #setMode(ChatAssistantMode)}.
   *
   * @since 5.1.0
   * @param mobileMode {@code true} for {@link ChatAssistantMode#MOBILE}, {@code false} for {@link
   *     ChatAssistantMode#DESKTOP}
   */
  public void setMobileMode(boolean mobileMode) {
    setMode(mobileMode ? ChatAssistantMode.MOBILE : ChatAssistantMode.DESKTOP);
  }

  /**
   * Returns true if the component is currently in {@link ChatAssistantMode#MOBILE} mode.
   *
   * @since 5.1.0
   */
  public boolean isMobileMode() {
    return isMobile();
  }

  /**
   * Adds a listener that is notified whenever the component switches between {@link
   * ChatAssistantMode#MOBILE} and {@link ChatAssistantMode#DESKTOP} mode.
   *
   * @since 5.1.0
   * @param listener the listener to add; it receives the mode the component switched to
   * @return a registration for removing the listener
   */
  public Registration addModeChangedListener(ComponentEventListener<ModeChangedEvent> listener) {
    return addListener(ModeChangedEvent.class, listener);
  }

  /**
   * Event fired when the chat assistant switches between mobile and desktop mode.
   *
   * @since 5.1.0
   */
  public static class ModeChangedEvent extends ComponentEvent<ChatAssistant<?>> {

    private final ChatAssistantMode mode;

    protected ModeChangedEvent(
        ChatAssistant<?> source, boolean fromClient, ChatAssistantMode mode) {
      super(source, fromClient);
      this.mode = mode;
    }

    /** Returns the mode the component switched to. */
    public ChatAssistantMode getMode() {
      return mode;
    }
  }

  /**
   * Adds a listener that is notified when the chat window's own size crosses the given threshold.
   * At least one of {@code width}/{@code height} must be non-null; a {@code null} axis is not
   * tracked. When both are given, the listener fires only when both are simultaneously satisfied
   * (AND).
   *
   * <p>The chat window only has a size while it is open, so the listener observes size changes
   * (drag resize, {@link #setWindowWidth}/{@link #setWindowHeight}, or viewport clamping) while
   * open. On each open it is invoked once with the current state, then only when the size crosses
   * the threshold. The threshold is inclusive: a window exactly at the threshold counts as above it
   * ({@link ScreenSizeEvent#isAboveThreshold()} is {@code true}). Each listener only receives
   * events for its own threshold.
   *
   * @since 5.1.0
   * @param width the width threshold in pixels, or {@code null} to ignore width
   * @param height the height threshold in pixels, or {@code null} to ignore height
   * @param listener the listener to add
   * @return a registration for removing the listener
   */
  public Registration addScreenSizeListener(
      Integer width, Integer height, ComponentEventListener<ScreenSizeEvent> listener) {
    Objects.requireNonNull(listener, "Listener cannot be null");
    if (width == null && height == null) {
      throw new IllegalArgumentException("At least one of width or height must be provided");
    }
    if ((width != null && width <= 0) || (height != null && height <= 0)) {
      throw new IllegalArgumentException("Thresholds must be greater than 0");
    }

    int key = ++screenSizeKeySeq;
    screenSizeListeners.put(key, new ScreenSizeListenerEntry(width, height, listener));
    if (this.getUI().isPresent()) {
      applyScreenSizeListener(key);
    }

    return () -> {
      screenSizeListeners.remove(key);
      this.getElement()
          .executeJs("window.fcChatAssistantScreenSizeOff?.($0, $1);", this.getElement(), key);
    };
  }

  /**
   * (Re)registers a single chat-window size observer on the client. Called on attach and on each
   * popover/dialog open (the surface content is rebuilt each open); the JS replaces any existing
   * observer for the key and re-delivers the current state, so it is safe to call repeatedly.
   *
   * <p>The observed element is {@link #container}, the content surface that is moved between the
   * desktop popover ({@link #overlay}) and the mobile dialog ({@link #mobileChatWindow}). Observing
   * it (rather than {@code overlay}) keeps the listener working in both modes: the mobile dialog
   * host has no size of its own, and a {@code ResizeObserver} follows the element across DOM moves.
   */
  private void applyScreenSizeListener(Integer key) {
    ScreenSizeListenerEntry entry = screenSizeListeners.get(key);
    if (entry == null) {
      return;
    }
    this.getElement()
        .executeJs(
            "window.fcChatAssistantScreenSize($0, $1, $2, $3, $4);",
            this.getElement(),
            container,
            key,
            entry.width,
            entry.height);
  }

  /** Per-key bookkeeping for a screen-size listener: its thresholds and the listener to invoke. */
  private static final class ScreenSizeListenerEntry implements Serializable {
    private final Integer width;
    private final Integer height;
    private final ComponentEventListener<ScreenSizeEvent> listener;

    ScreenSizeListenerEntry(
        Integer width, Integer height, ComponentEventListener<ScreenSizeEvent> listener) {
      this.width = width;
      this.height = height;
      this.listener = listener;
    }
  }

  /**
   * Direction in which the chat window crossed a configured threshold.
   *
   * @since 5.1.0
   */
  public enum ScreenSizeDirection {
    /** The chat window grew to or past the threshold (it is now at or above it). */
    INCREASED,
    /** The chat window shrank below the threshold (it is now under it). */
    DECREASED
  }

  /**
   * Event fired when the chat window's size crosses a width and/or height threshold registered
   * through {@link #addScreenSizeListener(Integer, Integer, ComponentEventListener)}. It reports
   * the crossing direction and the configured threshold(s); no live size is exposed.
   *
   * @since 5.1.0
   */
  public static class ScreenSizeEvent extends ComponentEvent<ChatAssistant<?>> {

    private final Integer widthThreshold;
    private final Integer heightThreshold;
    private final boolean aboveThreshold;

    protected ScreenSizeEvent(
        ChatAssistant<?> source,
        boolean fromClient,
        Integer widthThreshold,
        Integer heightThreshold,
        boolean aboveThreshold) {
      super(source, fromClient);
      this.widthThreshold = widthThreshold;
      this.heightThreshold = heightThreshold;
      this.aboveThreshold = aboveThreshold;
    }

    /** The configured width threshold in pixels, or {@code null} if width was not tracked. */
    public Integer getWidthThreshold() {
      return widthThreshold;
    }

    /** The configured height threshold in pixels, or {@code null} if height was not tracked. */
    public Integer getHeightThreshold() {
      return heightThreshold;
    }

    /**
     * Returns {@code true} when the chat window is now at or above the threshold (it increased past
     * it), {@code false} when it is now below (it decreased under it).
     */
    public boolean isAboveThreshold() {
      return aboveThreshold;
    }

    /** Convenience view of {@link #isAboveThreshold()} as a direction. */
    public ScreenSizeDirection getDirection() {
      return aboveThreshold ? ScreenSizeDirection.INCREASED : ScreenSizeDirection.DECREASED;
    }
  }

  /**
   * Returns the maximum screen width, in pixels, below which mobile mode is activated
   * automatically.
   *
   * @since 5.1.0
   * @return the breakpoint in pixels
   */
  public int getMobileBreakpoint() {
    return mobileBreakpoint;
  }

  /**
   * Enables or disables automatic switching between mobile and desktop mode based on the configured
   * breakpoint. Automatic switching is <b>disabled by default</b>; it is enabled either by defining
   * a breakpoint in the constructor or by calling this method with {@code true}. Enable it only
   * after preparing the mobile experience (e.g. providing a way to close the full-screen dialog).
   *
   * <p>When disabled, the component is left in whatever mode it is currently in (freeze), and the
   * mode can only be changed manually via {@link #setMode(ChatAssistantMode)}. When enabled, the
   * breakpoint is evaluated against the current viewport width. If no breakpoint was configured,
   * the default ({@value #DEFAULT_MOBILE_BREAKPOINT}px) is used.
   *
   * @since 5.1.0
   * @param enabled {@code true} to switch automatically on viewport changes, {@code false} to
   *     freeze
   */
  public void setMobileModeSwitchingEnabled(boolean enabled) {
    if (this.mobileModeSwitchingEnabled == enabled) {
      return;
    }
    this.mobileModeSwitchingEnabled = enabled;
    if (enabled) {
      this.getElement()
          .executeJs(
              "window.fcChatAssistantMobileMode($0, $1);",
              this.getElement(),
              this.mobileBreakpoint);
    } else {
      this.getElement().executeJs("window.fcChatAssistantMobileModeOff($0);", this.getElement());
    }
  }

  /**
   * Returns whether automatic switching between mobile and desktop mode is enabled.
   *
   * @since 5.1.0
   * @return {@code true} if automatic switching is enabled
   */
  public boolean isMobileModeSwitchingEnabled() {
    return mobileModeSwitchingEnabled;
  }
}
