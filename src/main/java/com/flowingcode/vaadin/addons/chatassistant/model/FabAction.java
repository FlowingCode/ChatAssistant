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
package com.flowingcode.vaadin.addons.chatassistant.model;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.function.SerializableRunnable;
import java.io.Serializable;
import java.util.Objects;
import lombok.Builder;
import lombok.Getter;

/**
 * One of the actions the floating action button offers in a menu instead of opening the chat
 * window, such as asking the assistant, talking to a person, or opening a page. Its text and
 * description are plain text.
 *
 * @since 5.3.0
 */
@Getter
public final class FabAction implements Serializable {

  private static final long serialVersionUID = 1L;

  /** What the action is called */
  private final String text;

  /** A line under the text that tells more, or {@code null} for none */
  private final String description;

  /**
   * An icon or a picture shown before the text, or {@code null} for none. Like any component, it
   * shows in one place at a time: give each action, and each chat assistant, its own.
   */
  private final Component icon;

  /** What choosing the action does, or {@code null} to open the chat window */
  private final SerializableRunnable onClick;

  @Builder
  private FabAction(String text, String description, Component icon, SerializableRunnable onClick) {
    this.text = Objects.requireNonNull(text, "The text cannot be null");
    if (text.isBlank()) {
      throw new IllegalArgumentException("The text cannot be blank");
    }
    this.description = description;
    this.icon = icon;
    this.onClick = onClick;
  }
}
