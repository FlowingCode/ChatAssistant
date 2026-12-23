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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.flowingcode.vaadin.addons.chatassistant.ChatAssistant.FabMessageClosedEvent;
import com.flowingcode.vaadin.addons.chatassistant.model.ChatAssistantMode;
import com.flowingcode.vaadin.addons.chatassistant.model.ChatPresentation;
import com.flowingcode.vaadin.addons.chatassistant.model.FabAction;
import com.flowingcode.vaadin.addons.chatassistant.model.FabMessage;
import com.flowingcode.vaadin.addons.chatassistant.model.FabVariant;
import com.flowingcode.vaadin.addons.chatassistant.model.Message;
import com.flowingcode.vaadin.addons.chatassistant.model.ResizeIndicatorStyle;
import com.flowingcode.vaadin.addons.chatassistant.model.WindowVariant;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.KeyModifier;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.internal.UIInternals;
import com.vaadin.flow.function.DeploymentConfiguration;
import com.vaadin.flow.server.VaadinSession;
import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.After;
import org.junit.Test;

/**
 * Unit tests for the pure-Java logic in {@link ChatAssistant} that does not require an attached UI:
 * FAB margin parsing, unread-message clamping, screen-size listener argument validation, and the
 * {@link FabVariant} mapping. These are exercised on an unattached component (no UI/DOM), mirroring
 * the lightweight style of {@code SerializationTest}.
 */
public class ChatAssistantLogicTest {

  private ChatAssistant<Message> newChatAssistant() {
    return new ChatAssistant<>();
  }

  // parseFabMargin -----------------------------------------------------------

  @Test
  public void parseFabMargin_null_returnsDefault() {
    assertEquals(ChatAssistant.DEFAULT_FAB_MARGIN, newChatAssistant().parseFabMargin(null));
  }

  @Test
  public void parseFabMargin_plainNumber_isParsed() {
    assertEquals(30, newChatAssistant().parseFabMargin("30"));
  }

  @Test
  public void parseFabMargin_withPxSuffixAndWhitespace_isParsed() {
    assertEquals(42, newChatAssistant().parseFabMargin("  42px "));
  }

  @Test
  public void parseFabMargin_invalid_returnsDefault() {
    assertEquals(
        ChatAssistant.DEFAULT_FAB_MARGIN, newChatAssistant().parseFabMargin("not-a-number"));
  }

  @Test
  public void parseFabMargin_negative_returnsDefault() {
    assertEquals(ChatAssistant.DEFAULT_FAB_MARGIN, newChatAssistant().parseFabMargin("-5"));
  }

  // setUnreadMessages clamping ----------------------------------------------

  @Test
  public void setUnreadMessages_negative_clampsToZero() {
    ChatAssistant<Message> ca = newChatAssistant();
    ca.setUnreadMessages(-5);
    assertEquals(0, ca.getUnreadMessages());
  }

  @Test
  public void setUnreadMessages_aboveMax_clampsTo99() {
    ChatAssistant<Message> ca = newChatAssistant();
    ca.setUnreadMessages(150);
    assertEquals(99, ca.getUnreadMessages());
  }

  @Test
  public void setUnreadMessages_inRange_isUnchanged() {
    ChatAssistant<Message> ca = newChatAssistant();
    ca.setUnreadMessages(7);
    assertEquals(7, ca.getUnreadMessages());
  }

  @Test
  public void setUnreadMessages_boundaries_areKept() {
    ChatAssistant<Message> ca = newChatAssistant();
    ca.setUnreadMessages(0);
    assertEquals(0, ca.getUnreadMessages());
    ca.setUnreadMessages(99);
    assertEquals(99, ca.getUnreadMessages());
  }

  // addScreenSizeListener validation ----------------------------------------

  @Test
  public void addScreenSizeListener_nullListener_throws() {
    ChatAssistant<Message> ca = newChatAssistant();
    assertThrows(NullPointerException.class, () -> ca.addScreenSizeListener(100, 100, null));
  }

  @Test
  public void addScreenSizeListener_bothThresholdsNull_throws() {
    ChatAssistant<Message> ca = newChatAssistant();
    assertThrows(
        IllegalArgumentException.class, () -> ca.addScreenSizeListener(null, null, ev -> {}));
  }

  @Test
  public void addScreenSizeListener_nonPositiveThreshold_throws() {
    ChatAssistant<Message> ca = newChatAssistant();
    assertThrows(IllegalArgumentException.class, () -> ca.addScreenSizeListener(0, null, ev -> {}));
  }

  @Test
  public void addScreenSizeListener_validThreshold_returnsRegistration() {
    ChatAssistant<Message> ca = newChatAssistant();
    assertNotNull(ca.addScreenSizeListener(200, null, ev -> {}));
  }

  // FabVariant -------------------------------------------------------------

  @Test
  public void fabVariant_sizeClassification_isCorrect() {
    assertTrue(FabVariant.SMALL.isSizeVariant());
    assertTrue(FabVariant.LARGE.isSizeVariant());
    assertFalse(FabVariant.SUCCESS.isSizeVariant());
    assertFalse(FabVariant.ERROR.isSizeVariant());
    assertFalse(FabVariant.LUMO_CONTRAST.isSizeVariant());
    assertFalse(FabVariant.PRIMARY.isSizeVariant());
  }

  @Test
  public void fabVariant_colorMapping_hasThemeVariantAndAuraClass() {
    // SUCCESS maps to a Lumo variant plus an Aura accent class (Aura styles accents via CSS class,
    // not the theme attribute), so the color renders under both themes.
    assertEquals(ButtonVariant.LUMO_SUCCESS, FabVariant.SUCCESS.getButtonVariant());
    assertEquals("aura-accent-green", FabVariant.SUCCESS.getAuraClass());
  }

  @Test
  public void fabVariant_colorMapping_withoutAuraClass() {
    // PRIMARY is cross-theme via its token, so it needs no extra Aura class.
    assertEquals(ButtonVariant.LUMO_PRIMARY, FabVariant.PRIMARY.getButtonVariant());
    assertNull(FabVariant.PRIMARY.getAuraClass());
  }

  // isFabMovable effective state --------------------------------------------

  @Test
  public void isFabMovable_reflectsEffectiveDragState() {
    ChatAssistant<Message> ca = newChatAssistant();
    // Defaults: movable and anchored to the viewport, so the FAB is draggable.
    assertTrue(ca.isFabMovable());
    // A container-anchored FAB cannot be dragged, even though the movable preference is unchanged.
    ca.setFabAnchoredToViewport(false);
    assertFalse(ca.isFabMovable());
    // Re-anchoring to the viewport restores draggability.
    ca.setFabAnchoredToViewport(true);
    assertTrue(ca.isFabMovable());
    // Turning off movable makes it non-draggable regardless of anchoring.
    ca.setFabMovable(false);
    assertFalse(ca.isFabMovable());
  }

  // openShortcut -------------------------------------------------------------

  @Test
  public void openShortcut_isOffByDefault() {
    final ChatAssistant<Message> chat = newChatAssistant();
    assertFalse(chat.getElement().hasAttribute("open-shortcut"));
    assertFalse(chat.fab.getElement().hasAttribute("aria-keyshortcuts"));
  }

  @Test
  public void openShortcut_isSentToTheClientAndToldToAssistiveTechnology() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setOpenShortcut(Key.KEY_K, KeyModifier.SHIFT, KeyModifier.ALT);
    assertEquals(
        "{\"keys\":[\"KeyK\"],\"modifiers\":[\"Alt\",\"Shift\"]}",
        chat.getElement().getAttribute("open-shortcut"));
    assertEquals("Alt+Shift+K", chat.fab.getElement().getAttribute("aria-keyshortcuts"));
  }

  @Test
  public void openShortcut_escapesTheKeys() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setOpenShortcut(Key.of("\"", "\\"), KeyModifier.CONTROL);
    assertEquals(
        "{\"keys\":[\"\\\"\",\"\\\\\"],\"modifiers\":[\"Control\"]}",
        chat.getElement().getAttribute("open-shortcut"));
  }

  @Test
  public void openShortcut_nullKeyRemovesIt() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setOpenShortcut(Key.SPACE, KeyModifier.CONTROL);
    assertEquals("Control+Space", chat.fab.getElement().getAttribute("aria-keyshortcuts"));
    chat.setOpenShortcut(null);
    assertFalse(chat.getElement().hasAttribute("open-shortcut"));
    assertFalse(chat.fab.getElement().hasAttribute("aria-keyshortcuts"));
  }

  @Test
  public void openShortcut_namesPunctuationAsAssistiveTechnologyReadsIt() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setOpenShortcut(Key.SLASH, KeyModifier.CONTROL);
    assertEquals("Control+/", chat.fab.getElement().getAttribute("aria-keyshortcuts"));
    chat.setOpenShortcut(Key.of("+"), KeyModifier.META);
    assertEquals("Meta+Plus", chat.fab.getElement().getAttribute("aria-keyshortcuts"));
  }

  /** A key alone or with Shift types text, so it would take the characters people type */
  @Test
  public void openShortcut_needsControlAltOrMeta() {
    final ChatAssistant<Message> chat = newChatAssistant();
    assertThrows(IllegalArgumentException.class, () -> chat.setOpenShortcut(Key.KEY_K));
    assertThrows(
        IllegalArgumentException.class, () -> chat.setOpenShortcut(Key.KEY_K, KeyModifier.SHIFT));
    assertFalse(chat.getElement().hasAttribute("open-shortcut"));
  }

  @Test
  public void openShortcut_rejectsAModifierAsItsKey() {
    final ChatAssistant<Message> chat = newChatAssistant();
    assertThrows(
        IllegalArgumentException.class, () -> chat.setOpenShortcut(Key.SHIFT, KeyModifier.ALT));
  }

  @Test
  public void openShortcut_rejectsOtherModifiers() {
    final ChatAssistant<Message> chat = newChatAssistant();
    assertThrows(
        IllegalArgumentException.class,
        () -> chat.setOpenShortcut(Key.KEY_K, KeyModifier.ALT_GRAPH));
  }

  // unreadCountInTitle -------------------------------------------------------

  @Test
  public void unreadCountInTitle_isOffByDefault() {
    assertFalse(newChatAssistant().isUnreadCountInTitle());
  }

  @Test
  public void unreadCountInTitle_isSentToTheClient() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setUnreadCountInTitle(true);
    assertTrue(chat.getElement().hasAttribute("unread-in-title"));
    chat.setUnreadCountInTitle(false);
    assertFalse(chat.isUnreadCountInTitle());
  }

  @Test
  public void unreadMessages_areSentToTheClientAsShownOnTheBadge() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setUnreadMessages(150);
    assertEquals("99", chat.getElement().getAttribute("unread"));
    chat.setUnreadMessages(-1);
    assertEquals("0", chat.getElement().getAttribute("unread"));
  }

  // fabPositionMemory --------------------------------------------------------

  @Test
  public void fabPositionMemory_isOffByDefault() {
    assertEquals(Duration.ZERO, newChatAssistant().getFabPositionMemory());
  }

  @Test
  public void fabPositionMemory_isSetFromTheBuilder() {
    final ChatAssistant<Message> chat =
        ChatAssistant.<Message>builder().fabPositionMemory(Duration.ofMinutes(2)).build();
    assertEquals(Duration.ofMinutes(2), chat.getFabPositionMemory());
  }

  @Test
  public void fabPositionMemory_rejectsNegativeTimeouts() {
    final ChatAssistant<Message> chat = newChatAssistant();
    assertThrows(
        IllegalArgumentException.class, () -> chat.setFabPositionMemory(Duration.ofSeconds(-1)));
  }

  @Test
  public void fabPositionMemory_rejectsTimeoutsUnderOneMillisecond() {
    final ChatAssistant<Message> chat = newChatAssistant();
    assertThrows(
        IllegalArgumentException.class, () -> chat.setFabPositionMemory(Duration.ofNanos(1)));
  }

  @Test
  public void fabPositionMemory_isSentToTheClientInMilliseconds() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setFabPositionMemory(Duration.ofMinutes(2));
    assertEquals("120000", chat.fab.getElement().getAttribute("position-memory"));
  }

  @Test
  public void fabPositionMemory_zeroRemovesTheClientAttribute() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setFabPositionMemory(Duration.ofMinutes(2));
    chat.setFabPositionMemory(Duration.ZERO);
    assertFalse(chat.fab.getElement().hasAttribute("position-memory"));
  }

  // windowSizeMemory ---------------------------------------------------------

  @Test
  public void windowSizeMemory_isOffByDefault() {
    assertEquals(Duration.ZERO, newChatAssistant().getWindowSizeMemory());
  }

  @Test
  public void windowSizeMemory_isSetFromTheBuilder() {
    final ChatAssistant<Message> chat =
        ChatAssistant.<Message>builder().windowSizeMemory(Duration.ofDays(30)).build();
    assertEquals(Duration.ofDays(30), chat.getWindowSizeMemory());
  }

  @Test
  public void windowSizeMemory_rejectsNegativeTimeouts() {
    final ChatAssistant<Message> chat = newChatAssistant();
    assertThrows(
        IllegalArgumentException.class, () -> chat.setWindowSizeMemory(Duration.ofSeconds(-1)));
  }

  @Test
  public void windowSizeMemory_rejectsTimeoutsUnderOneMillisecond() {
    final ChatAssistant<Message> chat = newChatAssistant();
    assertThrows(
        IllegalArgumentException.class, () -> chat.setWindowSizeMemory(Duration.ofNanos(1)));
    assertEquals(Duration.ZERO, chat.getWindowSizeMemory());
  }

  @Test
  public void windowSizeMemory_isSentToTheClientInMilliseconds() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setWindowSizeMemory(Duration.ofMinutes(2));
    assertEquals("120000", chat.getElement().getAttribute("size-memory"));
  }

  @Test
  public void windowSizeMemory_zeroRemovesTheClientAttribute() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setWindowSizeMemory(Duration.ofMinutes(2));
    chat.setWindowSizeMemory(Duration.ZERO);
    assertFalse(chat.getElement().hasAttribute("size-memory"));
  }

  @Test
  public void fabPositionMemory_isLeftUnchangedWhenTheTimeoutIsRejected() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setFabPositionMemory(Duration.ofMinutes(2));
    assertThrows(
        ArithmeticException.class,
        () -> chat.setFabPositionMemory(Duration.ofSeconds(Long.MAX_VALUE)));
    assertEquals(Duration.ofMinutes(2), chat.getFabPositionMemory());
    assertEquals("120000", chat.fab.getElement().getAttribute("position-memory"));
  }

  // visibility ---------------------------------------------------------------

  /** Attaching keeps the assistant hidden if its caller hid it, as a layout does on some views */
  @Test
  public void attachingKeepsAnAssistantItsCallerHid() {
    final UI ui = currentUI();
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.setVisible(false);

    ui.add(chat);

    assertFalse(chat.isVisible());
  }

  /** A second instance is hidden while it is one, and shown once it is the only one */
  @Test
  public void aSecondInstanceIsShownOnceItIsTheOnlyOne() {
    final UI ui = currentUI();
    final ChatAssistant<Message> first = newChatAssistant();
    final ChatAssistant<Message> second = newChatAssistant();
    ui.add(first, second);
    assertTrue(first.isVisible());
    assertFalse(second.isVisible());

    ui.remove(first, second);
    ui.add(second);

    assertTrue(second.isVisible());
  }

  private static UI currentUI() {
    final UI ui = new UI();
    UI.setCurrent(ui);
    return ui;
  }

  @After
  public void clearCurrentUI() {
    UI.setCurrent(null);
  }

  // FAB message ---------------------------------------------------------------

  private static List<FabMessageClosedEvent.Reason> closings(ChatAssistant<Message> ca) {
    List<FabMessageClosedEvent.Reason> reasons = new ArrayList<>();
    ca.addFabMessageClosedListener(ev -> reasons.add(ev.getReason()));
    return reasons;
  }

  @Test
  public void showFabMessage_showsItWhileTheWindowIsClosed() {
    ChatAssistant<Message> ca = newChatAssistant();

    assertTrue(ca.showFabMessage("Need help?", Duration.ofSeconds(10)));
    assertTrue(ca.isFabMessageVisible());
  }

  @Test
  public void showFabMessage_isIgnoredWhileTheWindowIsOpen() {
    ChatAssistant<Message> ca = newChatAssistant();
    ca.open();

    assertFalse(ca.showFabMessage("Need help?", Duration.ofSeconds(10)));
    assertFalse(ca.isFabMessageVisible());
  }

  @Test
  public void showFabMessage_rejectsANonPositiveDuration() {
    ChatAssistant<Message> ca = newChatAssistant();

    assertThrows(IllegalArgumentException.class, () -> ca.showFabMessage("Hi", Duration.ZERO));
  }

  @Test
  public void openingTheWindow_closesTheFabMessage() {
    ChatAssistant<Message> ca = newChatAssistant();
    List<FabMessageClosedEvent.Reason> reasons = closings(ca);
    ca.showFabMessage("Need help?", Duration.ofSeconds(10));

    ca.open();

    assertFalse(ca.isFabMessageVisible());
    assertEquals(List.of(FabMessageClosedEvent.Reason.OPENED), reasons);
  }

  @Test
  public void hideFabMessage_reportsOnlyAMessageOnScreen() {
    ChatAssistant<Message> ca = newChatAssistant();
    List<FabMessageClosedEvent.Reason> reasons = closings(ca);
    ca.showFabMessage("Need help?", Duration.ofSeconds(10));

    ca.hideFabMessage();
    ca.hideFabMessage();

    assertEquals(List.of(FabMessageClosedEvent.Reason.HIDDEN), reasons);
  }

  /** The time of a replaced message must not hide the one that replaced it */
  @Test
  public void fabMessageTimeout_ofAReplacedMessageIsIgnored() {
    ChatAssistant<Message> ca = newChatAssistant();
    List<FabMessageClosedEvent.Reason> reasons = closings(ca);
    ca.showFabMessage("First", Duration.ofSeconds(10));
    ca.showFabMessage("Second", Duration.ofSeconds(10));

    ca.onFabMessageTimeout(0);
    assertTrue(ca.isFabMessageVisible());

    ca.onFabMessageTimeout(1);
    assertFalse(ca.isFabMessageVisible());
    assertEquals(
        List.of(FabMessageClosedEvent.Reason.HIDDEN, FabMessageClosedEvent.Reason.TIMEOUT),
        reasons);
  }

  @Test
  public void clickingAFabMessage_opensTheWindowByDefault() {
    ChatAssistant<Message> ca = newChatAssistant();
    List<FabMessageClosedEvent.Reason> reasons = closings(ca);
    ca.showFabMessage("Need help?", Duration.ofSeconds(10));

    ca.onFabMessageActivated(0);

    assertTrue(ca.isOpened());
    assertEquals(List.of(FabMessageClosedEvent.Reason.ACTIVATED), reasons);
  }

  @Test
  public void clickingAFabMessage_runsItsAction() {
    ChatAssistant<Message> ca = newChatAssistant();
    List<String> clicks = new ArrayList<>();
    ca.showFabMessage(FabMessage.builder()
        .text("I've checked your ticket.")
        .senderName("Ana")
        .timeLabel("2 min ago")
        .onClick(() -> clicks.add("reply"))
        .build());

    ca.onFabMessageActivated(0);

    assertEquals(List.of("reply"), clicks);
    assertFalse(ca.isOpened());
    assertFalse(ca.isFabMessageVisible());
  }

  /** A click on a replaced message must not run the action of the one that replaced it */
  @Test
  public void clickingAReplacedFabMessage_doesNothing() {
    ChatAssistant<Message> ca = newChatAssistant();
    List<String> clicks = new ArrayList<>();
    ca.showFabMessage("First", Duration.ofSeconds(10));
    ca.showFabMessage(
        FabMessage.builder().text("Second").onClick(() -> clicks.add("second")).build());

    ca.onFabMessageActivated(0);

    assertTrue(clicks.isEmpty());
    assertTrue(ca.isFabMessageVisible());
  }

  @Test
  public void fabMessage_hasADefaultDurationAndRejectsANonPositiveOne() {
    assertEquals(FabMessage.DEFAULT_DURATION, FabMessage.builder().text("Hi").build().getDuration());
    assertThrows(IllegalArgumentException.class,
        () -> FabMessage.builder().text("Hi").duration(Duration.ofSeconds(-1)).build());
  }

  private ChatAssistant<Message> withActions(FabAction... actions) {
    ChatAssistant<Message> ca = newChatAssistant();
    ca.setFabActions(List.of(actions));
    return ca;
  }

  /** Clicks the menu item at the given position, as the user does */
  private static void choose(ChatAssistant<Message> ca, int index) throws Exception {
    java.lang.reflect.Field field = ChatAssistant.class.getDeclaredField("fabMenu");
    field.setAccessible(true);
    Component item = ((Div) field.get(ca)).getChildren().toList().get(index);
    ComponentUtil.fireEvent(item, new ClickEvent<>(item));
  }

  @Test
  public void fabWithoutActions_opensTheWindow() {
    ChatAssistant<Message> ca = newChatAssistant();

    ca.onClick();

    assertTrue(ca.isOpened());
    assertFalse(ca.isFabMenuOpened());
  }

  @Test
  public void fabWithActions_togglesTheMenuInsteadOfTheWindow() {
    ChatAssistant<Message> ca = withActions(FabAction.builder().text("Ask").build());

    ca.onClick();
    assertTrue(ca.isFabMenuOpened());
    assertFalse(ca.isOpened());

    ca.onClick();
    assertFalse(ca.isFabMenuOpened());
    assertFalse(ca.isOpened());
  }

  @Test
  public void choosingAnAction_runsItAndClosesTheMenu() throws Exception {
    AtomicInteger runs = new AtomicInteger();
    ChatAssistant<Message> ca = withActions(
        FabAction.builder().text("Ask").build(),
        FabAction.builder().text("Docs").onClick(runs::incrementAndGet).build());
    ca.openFabMenu();

    choose(ca, 1);

    assertEquals(1, runs.get());
    assertFalse(ca.isFabMenuOpened());
    assertFalse(ca.isOpened());
  }

  @Test
  public void anActionWithoutItsOwnClick_opensTheWindow() throws Exception {
    ChatAssistant<Message> ca = withActions(FabAction.builder().text("Ask").build());
    ca.openFabMenu();

    choose(ca, 0);

    assertTrue(ca.isOpened());
  }

  @Test
  public void openingTheMenu_hidesTheFabMessage_andBlocksNewOnes() {
    ChatAssistant<Message> ca = withActions(FabAction.builder().text("Ask").build());
    ca.showFabMessage("Need help?", Duration.ofSeconds(10));

    assertTrue(ca.openFabMenu());

    assertFalse(ca.isFabMessageVisible());
    assertFalse(ca.showFabMessage("Need help?", Duration.ofSeconds(10)));
  }

  @Test
  public void openingTheWindow_closesTheMenu() {
    ChatAssistant<Message> ca = withActions(FabAction.builder().text("Ask").build());
    ca.openFabMenu();

    ca.open();

    assertFalse(ca.isFabMenuOpened());
  }

  @Test
  public void removingTheActions_closesTheMenu_andTheFabOpensTheWindowAgain() {
    ChatAssistant<Message> ca = withActions(FabAction.builder().text("Ask").build());
    ca.openFabMenu();

    ca.setFabActions(List.of());
    assertFalse(ca.isFabMenuOpened());

    ca.onClick();
    assertTrue(ca.isOpened());
  }

  /** The browser tells assistive technology the FAB opens a menu only while it offers actions */
  @Test
  public void theFabIsMarkedAsOpeningAMenu_whileItOffersActions() {
    ChatAssistant<Message> ca = withActions(FabAction.builder().text("Ask").build());
    assertTrue(ca.fab.getElement().hasAttribute("data-fab-menu"));

    ca.setFabActions(List.of());
    assertFalse(ca.fab.getElement().hasAttribute("data-fab-menu"));
  }

  @Test
  public void theMenuIsNotOpenedWithoutActions() {
    assertFalse(newChatAssistant().openFabMenu());
  }

  @Test
  public void aClickThatArrivesAfterTheMenuClosed_doesNothing() throws Exception {
    AtomicInteger runs = new AtomicInteger();
    ChatAssistant<Message> ca =
        withActions(FabAction.builder().text("Docs").onClick(runs::incrementAndGet).build());
    ca.openFabMenu();
    ca.closeFabMenu();

    choose(ca, 0);

    assertEquals(0, runs.get());
    assertFalse(ca.isOpened());
  }

  @Test
  public void settingTheActionsItReturns_keepsThem() {
    ChatAssistant<Message> ca = withActions(
        FabAction.builder().text("Ask").build(), FabAction.builder().text("Docs").build());

    ca.setFabActions(ca.getFabActions());

    assertEquals(2, ca.getFabActions().size());
  }

  @Test
  public void aNullAction_isRefused_andTheActionsStay() {
    ChatAssistant<Message> ca = withActions(FabAction.builder().text("Ask").build());
    List<FabAction> withNull = new ArrayList<>();
    withNull.add(null);

    assertThrows(NullPointerException.class, () -> ca.setFabActions(withNull));
    assertEquals(1, ca.getFabActions().size());
  }

  @Test
  public void anActionWithoutText_isRefused() {
    assertThrows(IllegalArgumentException.class, () -> FabAction.builder().text(" ").build());
  }

  @Test
  public void theMenuTellsWhenItOpensAndCloses() {
    ChatAssistant<Message> ca = withActions(FabAction.builder().text("Ask").build());
    List<Boolean> toggles = new ArrayList<>();
    ca.addFabMenuToggleListener(ev -> toggles.add(ev.isOpened()));

    ca.openFabMenu();
    ca.openFabMenu();
    ca.closeFabMenu();
    ca.closeFabMenu();

    assertEquals(List.of(true, false), toggles);
  }

  // window content -----------------------------------------------------------

  private static boolean isShownInTheWindow(ChatAssistant<?> ca, Component component) {
    return component.getParent()
        .filter(wrapper -> wrapper.getParent().orElse(null) == ca.container)
        .filter(wrapper -> wrapper.getElement().getClassList()
            .contains("fc-chat-assistant-window-content"))
        .isPresent();
  }

  @Test
  public void aWindowContent_isShownInPlaceOfTheConversation_untilItIsCleared() {
    ChatAssistant<Message> ca = newChatAssistant();
    Div home = new Div();

    ca.setWindowContent(home);

    assertEquals(home, ca.getWindowContent().orElseThrow());
    assertTrue(isShownInTheWindow(ca, home));
    assertTrue(ca.container.getElement().hasAttribute("window-content"));
    assertNotNull(ca.getHeaderComponent().getParent().orElse(null));

    ca.setWindowContent(null);

    assertTrue(ca.getWindowContent().isEmpty());
    assertTrue(home.getParent().isEmpty());
    assertFalse(ca.container.getElement().hasAttribute("window-content"));
    assertEquals(3, ca.container.getChildren().count());
  }

  @Test
  public void theClassesOfAWindowContent_stayTheCallers() {
    ChatAssistant<Message> ca = newChatAssistant();
    Div home = new Div();
    ca.setWindowContent(home);

    home.setClassName("home");

    assertEquals("home", home.getClassName());
    assertTrue(isShownInTheWindow(ca, home));
  }

  @Test
  public void anotherWindowContent_replacesTheOneShown() {
    ChatAssistant<Message> ca = newChatAssistant();
    Div home = new Div();
    Div messages = new Div();

    ca.setWindowContent(home);
    ca.setWindowContent(messages);

    assertTrue(home.getParent().isEmpty());
    assertTrue(isShownInTheWindow(ca, messages));
    assertEquals(4, ca.container.getChildren().count());
  }

  @Test
  public void aHeaderSetWhileAWindowContentIsShown_waitsBehindIt() {
    ChatAssistant<Message> ca = newChatAssistant();
    Div home = new Div();
    Div header = new Div();
    ca.setWindowContent(home);

    ca.setHeaderComponent(header);

    assertEquals(ca.container, header.getParent().orElseThrow());
    assertEquals(home, ca.getWindowContent().orElseThrow());
    assertTrue(ca.container.getElement().hasAttribute("window-content"));
  }

  @Test
  public void theConversation_cannotBeShownInPlaceOfItself() {
    ChatAssistant<Message> ca = newChatAssistant();

    assertThrows(IllegalArgumentException.class,
        () -> ca.setWindowContent(ca.getHeaderComponent()));
    assertThrows(IllegalArgumentException.class,
        () -> ca.setWindowContent(ca.getFooterComponent()));
    assertTrue(ca.getWindowContent().isEmpty());
  }

  // window styling -----------------------------------------------------------

  @Test
  public void noPadding_removesThePaddingOfBothSurfacesAndOfTheConversation() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.addWindowThemeVariants(WindowVariant.NO_PADDING);

    assertTrue(chat.hasWindowThemeVariant(WindowVariant.NO_PADDING));
    assertTrue(chat.chatWindow.getElement().getThemeList().contains("no-padding"));
    assertTrue(chat.getChildren().filter(Dialog.class::isInstance).findFirst().orElseThrow()
        .getElement().getThemeList().contains("no-padding"));
    assertFalse(chat.container.isPadding());

    chat.removeWindowThemeVariants(WindowVariant.NO_PADDING);
    assertFalse(chat.chatWindow.getElement().getThemeList().contains("no-padding"));
    assertTrue(chat.container.isPadding());
  }

  /** Coming back from mobile mode keeps the window without padding */
  @Test
  public void noPadding_survivesTheMobileMode() {
    final ChatAssistant<Message> chat = newChatAssistant();
    chat.addWindowThemeVariants(WindowVariant.NO_PADDING);
    chat.setMode(ChatAssistantMode.MOBILE);
    chat.setMode(ChatAssistantMode.DESKTOP);

    assertFalse(chat.container.isPadding());
  }

  @Test
  public void bodyComponent_takesThePlaceOfTheMessagesUntilRemoved() {
    final ChatAssistant<Message> chat = newChatAssistant();
    final Component messages = chat.container.getChildren().toList().get(1);
    final Div details = new Div();

    chat.setBodyComponent(details);

    assertEquals(Optional.of(details), chat.getBodyComponent());
    assertFalse(messages.getParent().isPresent());
    assertEquals(chat.container, details.getParent().flatMap(Component::getParent).orElse(null));
    final List<Component> children = chat.container.getChildren().toList();
    assertEquals(chat.getHeaderComponent(), children.get(0));
    assertEquals(chat.getFooterComponent(), children.get(2));
    assertEquals(1, chat.container.getFlexGrow((HasElement) details.getParent().get()), 0);

    chat.setBodyComponent(null);

    assertTrue(chat.getBodyComponent().isEmpty());
    assertEquals(messages, chat.container.getChildren().toList().get(1));
  }

  @Test
  public void bodyComponent_cannotBeTheHeaderOrTheFooter() {
    final ChatAssistant<Message> chat = newChatAssistant();
    assertThrows(IllegalArgumentException.class,
        () -> chat.setBodyComponent(chat.getHeaderComponent()));
    assertThrows(IllegalArgumentException.class,
        () -> chat.setBodyComponent(chat.getFooterComponent()));
  }

  @Test
  public void resizeIndicators_takeAStyleAndCanShowOnlyOnHover() {
    final ChatAssistant<Message> chat = newChatAssistant();
    assertEquals(ResizeIndicatorStyle.ARROW, chat.getResizeIndicatorStyle());

    chat.setResizeIndicatorStyle(ResizeIndicatorStyle.GRIP);
    chat.setResizeIndicatorsOnHover(true);

    assertEquals("grip", chat.overlay.getElement().getAttribute("resize-indicator"));
    assertTrue(chat.overlay.getElement().hasAttribute("resize-indicator-on-hover"));
    assertTrue(chat.isResizeIndicatorsOnHover());
  }

  /** The handles are sized and placed by the stylesheet, against their edge */
  @Test
  public void resizeHandles_nameTheirEdge() {
    final ChatAssistant<Message> chat = newChatAssistant();
    final List<String> edges = chat.overlay.getChildren()
        .filter(child -> child.getElement().getClassList().contains("fc-chat-assistant-resize-handle"))
        .map(child -> child.getElement().getAttribute("edge"))
        .toList();

    assertEquals(8, edges.size());
    assertTrue(edges.contains("top-left"));
  }

  // maximized ----------------------------------------------------------------

  // A dialog opens in a UI
  private ChatAssistant<Message> attachedChatAssistant() {
    final UI ui = new UI();
    UI.setCurrent(ui);
    final ChatAssistant<Message> chat = newChatAssistant();
    ui.add(chat);
    return chat;
  }

  private Dialog dialogOf(ChatAssistant<Message> chat) {
    return (Dialog) chat.getChildren().filter(Dialog.class::isInstance).findFirst().orElseThrow();
  }

  @Test
  public void maximizing_movesTheOpenConversationToTheDialogAndBack() {
    final ChatAssistant<Message> chat = attachedChatAssistant();
    final List<Boolean> changes = new ArrayList<>();
    chat.addMaximizedChangedListener(ev -> changes.add(ev.isMaximized()));
    chat.open();

    chat.setMaximized(true);

    assertTrue(chat.isMaximized());
    assertTrue(chat.isOpened());
    assertEquals(dialogOf(chat), chat.container.getParent().orElse(null));
    assertTrue(dialogOf(chat).isOpened());
    assertFalse(chat.chatWindow.isOpened());
    assertFalse(chat.isMobileMode());
    assertFalse(chat.container.isPadding());

    chat.setMaximized(false);
    assertTrue(chat.container.isPadding());

    assertEquals(chat.overlay, chat.container.getParent().orElse(null));
    assertTrue(chat.chatWindow.isOpened());
    assertFalse(dialogOf(chat).isOpened());
    assertEquals(List.of(true, false), changes);
  }

  @Test
  public void maximizing_aClosedWindowDoesNotOpenIt() {
    final ChatAssistant<Message> chat = attachedChatAssistant();
    chat.setMaximized(true);

    assertFalse(chat.isOpened());
    chat.open();
    assertTrue(dialogOf(chat).isOpened());
  }

  /** The window opens at its normal size again after it was closed maximized */
  @Test
  public void closing_restoresTheNormalSize() {
    final ChatAssistant<Message> chat = attachedChatAssistant();
    chat.open();
    chat.setMaximized(true);

    chat.close();

    assertFalse(chat.isMaximized());
    assertFalse(chat.isOpened());
    assertEquals(chat.overlay, chat.container.getParent().orElse(null));
  }

  /** Leaving mobile mode keeps a maximized window over the whole page */
  @Test
  public void maximized_survivesTheMobileMode() {
    final ChatAssistant<Message> chat = attachedChatAssistant();
    chat.open();
    chat.setMaximized(true);
    chat.setMode(ChatAssistantMode.MOBILE);
    chat.setMode(ChatAssistantMode.DESKTOP);

    assertTrue(chat.isMaximized());
    assertEquals(dialogOf(chat), chat.container.getParent().orElse(null));
    assertTrue(dialogOf(chat).isOpened());
  }

  // presentation -------------------------------------------------------------

  // A session that holds its lock, of a configuration in production mode, which Vaadin 25 reads as
  // components attach to it
  private static VaadinSession lockedSession() {
    final DeploymentConfiguration production = (DeploymentConfiguration) Proxy.newProxyInstance(
        DeploymentConfiguration.class.getClassLoader(),
        new Class<?>[] {DeploymentConfiguration.class},
        (proxy, method, args) -> {
          final Class<?> type = method.getReturnType();
          if (type == boolean.class) {
            return method.getName().equals("isProductionMode");
          }
          return type.isPrimitive() && type != void.class ? 0 : null;
        });
    return new VaadinSession(null) {
      @Override
      public boolean hasLock() {
        return true;
      }

      @Override
      public DeploymentConfiguration getConfiguration() {
        return production;
      }
    };
  }

  // The size observers registered anew in the browser, each delivering the size it finds
  private static long sizeObservations(ChatAssistant<Message> chat) {
    final UIInternals internals = chat.getUI().orElseThrow().getInternals();
    internals.getStateTree().runExecutionsBeforeClientResponse();
    return internals.dumpPendingJavaScriptInvocations().stream()
        .filter(js -> js.getInvocation().getExpression().contains("fcChatAssistantScreenSize("))
        .count();
  }

  @Test
  public void eachOpeningDeliversTheWindowSizeOnce() {
    final ChatAssistant<Message> chat = attachedChatAssistant();
    // Running what waits for the response takes the session's lock
    chat.getUI().orElseThrow().getInternals().setSession(lockedSession());
    chat.addScreenSizeListener(500, null, ev -> {});
    chat.setMaximized(true);
    sizeObservations(chat);

    chat.open();
    assertEquals(1, sizeObservations(chat));

    chat.setPresentation(ChatPresentation.INLINE);
    assertEquals(1, sizeObservations(chat));

    chat.open();
    assertEquals(0, sizeObservations(chat));

    chat.close();
    chat.open();
    assertEquals(1, sizeObservations(chat));
  }

  @Test
  public void inline_showsTheConversationInTheAssistantWithoutTheFab() {
    final ChatAssistant<Message> chat = attachedChatAssistant();
    final List<Boolean> openings = new ArrayList<>();
    chat.addOpenedChangeListener(ev -> openings.add(ev.isOpened()));

    chat.setPresentation(ChatPresentation.INLINE);
    chat.open();

    assertTrue(chat.isOpened());
    assertFalse(chat.fabWrapper.isVisible());
    final Component host = chat.container.getParent().orElseThrow();
    assertEquals(chat, host.getParent().orElse(null));
    assertTrue(host.isVisible());
    assertFalse(chat.chatWindow.isOpened());
    assertEquals("inline", chat.getElement().getAttribute("presentation"));

    chat.close();

    assertFalse(chat.isOpened());
    assertFalse(host.isVisible());
    assertEquals(List.of(true, false), openings);
  }

  /** The conversation moves between surfaces open, without telling listeners it closed */
  @Test
  public void presentation_carriesTheOpenStateOverSilently() {
    final ChatAssistant<Message> chat = attachedChatAssistant();
    chat.open();
    final List<Boolean> openings = new ArrayList<>();
    chat.addOpenedChangeListener(ev -> openings.add(ev.isOpened()));

    chat.setPresentation(ChatPresentation.INLINE);
    chat.setMaximized(true);
    chat.setMode(ChatAssistantMode.MOBILE);
    chat.setPresentation(ChatPresentation.FLOATING);

    assertTrue(chat.isOpened());
    assertEquals(dialogOf(chat), chat.container.getParent().orElse(null));
    assertTrue(chat.fabWrapper.isVisible());
    assertTrue(openings.isEmpty());
  }

  @Test
  public void inline_aShortcutShowsAndHidesTheConversationRatherThanAMenu() {
    final ChatAssistant<Message> chat = attachedChatAssistant();
    chat.setFabActions(List.of(FabAction.builder().text("Ask").build()));
    chat.setPresentation(ChatPresentation.INLINE);

    chat.onClick();
    assertTrue(chat.isOpened());
    assertFalse(chat.isFabMenuOpened());
    chat.onClick();
    assertFalse(chat.isOpened());
  }
}
