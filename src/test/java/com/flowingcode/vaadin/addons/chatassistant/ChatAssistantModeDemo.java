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

import com.flowingcode.vaadin.addons.chatassistant.ChatAssistant.ScreenSizeDirection;
import com.flowingcode.vaadin.addons.chatassistant.model.ChatAssistantMode;
import com.flowingcode.vaadin.addons.chatassistant.model.Message;
import com.flowingcode.vaadin.addons.demo.DemoSource;
import com.flowingcode.vaadin.addons.demo.SourcePosition;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.SvgIcon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.time.LocalDateTime;

@DemoSource(sourcePosition = SourcePosition.PRIMARY)
@PageTitle("Modes & Responsive Demo")
@Route(value = "chat-assistant/mode-demo", layout = ChatAssistantDemoView.class)
@CssImport("./styles/chat-assistant-styles-demo.css")
public class ChatAssistantModeDemo extends VerticalLayout {

  public ChatAssistantModeDemo() {
    SvgIcon icon = new SvgIcon("chatbot.svg");
    icon.setColor("currentColor");

    // Build the assistant with auto-switching enabled: setting a breakpoint makes it switch to
    // mobile (full-screen dialog) below 768px and back to desktop (anchored popover) above it.
    ChatAssistant<Message> chatAssistant =
        ChatAssistant.<Message>builder().fabIcon(icon).mobileBreakpoint(768).build();
    chatAssistant.setWindowWidth("400px");
    chatAssistant.setWindowHeight("400px");

    // The mode the assistant is in, which the automatic switching changes as the viewport crosses
    // the breakpoint; choosing one by hand only sticks while the switching is off
    RadioButtonGroup<ChatAssistantMode> mode =
        new RadioButtonGroup<>("Mode", ChatAssistantMode.values());
    mode.setItemLabelGenerator(m -> m == ChatAssistantMode.MOBILE ? "Mobile" : "Desktop");
    mode.setValue(chatAssistant.getMode());
    mode.addValueChangeListener(
        ev -> {
          if (ev.isFromClient()) {
            chatAssistant.setMode(ev.getValue());
          }
        });
    // React to every mode change, whether automatic or manual.
    chatAssistant.addModeChangedListener(
        ev -> {
          mode.setValue(ev.getMode());
          Notification.show("Switched to " + ev.getMode() + " mode");
        });

    // Freeze or resume the automatic switching on the configured breakpoint.
    Checkbox switching =
        new Checkbox(
            "Switch automatically below 768px", chatAssistant.isMobileModeSwitchingEnabled());
    switching.addValueChangeListener(
        ev -> chatAssistant.setMobileModeSwitchingEnabled(ev.getValue()));

    // React to the chat window's own size crossing a 500px width threshold (independent of the
    // viewport breakpoint above). Fires once on registration and then on every crossing.
    Span width = new Span("Open the window to measure it");
    chatAssistant.addScreenSizeListener(
        500,
        null,
        ev ->
            width.setText(
                ev.getDirection() == ScreenSizeDirection.INCREASED
                    ? "The window is 500px wide or more"
                    : "The window is narrower than 500px"));

    // Move the FAB back to its configured corner after it has been dragged.
    Button reset = new Button("Reset FAB position", ev -> chatAssistant.resetFabPosition());

    // Seed the conversation with a greeting and open the window.
    chatAssistant.sendMessage(
        Message.builder()
            .content("Resize the window to switch modes.")
            .messageTime(LocalDateTime.now())
            .name("Assistant")
            .avatar("chatbot.png")
            .build());
    chatAssistant.setOpened(true);

    add(
        DemoSection.grid(
            new DemoSection(VaadinIcon.MOBILE, "Mode",
                "Full screen on a phone, next to the FAB on a desktop", switching, mode),
            new DemoSection(VaadinIcon.ARROWS_LONG_H, "Window width",
                "Told whenever the window crosses 500px; resize it to see", width),
            new DemoSection(VaadinIcon.LOCATION_ARROW, "FAB position",
                "Drag the FAB around, then put it back in its corner", reset)),
        chatAssistant);
  }
}
