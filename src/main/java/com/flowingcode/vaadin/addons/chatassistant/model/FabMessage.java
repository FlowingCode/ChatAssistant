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

import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.function.SerializableRunnable;
import java.io.Serializable;
import java.time.Duration;
import java.util.Objects;
import lombok.Builder;
import lombok.Getter;

/**
 * A short message shown next to the floating action button, like a speech bubble: a greeting, or a
 * preview of a reply that arrived while the chat window was closed. Its text and the optional
 * sender name and time line are plain text.
 *
 * @since 5.3.0
 */
@Getter
public final class FabMessage implements Serializable {

  private static final long serialVersionUID = 1L;

  /** How long a message stays on screen when it does not say */
  public static final Duration DEFAULT_DURATION = Duration.ofSeconds(10);

  /** The text of the message */
  private final String text;

  /** How long it stays on screen, while the pointer or the keyboard focus is not on it */
  private final Duration duration;

  /** The picture of who sends it, or {@code null} for none */
  private final Avatar avatar;

  /** The name of who sends it, shown under the text, or {@code null} for none */
  private final String senderName;

  /** When it was sent, already formatted, such as "2 min ago", or {@code null} for none */
  private final String timeLabel;

  /** What clicking the message does, or {@code null} to open the chat window */
  private final SerializableRunnable onClick;

  @Builder
  private FabMessage(String text, Duration duration, Avatar avatar, String senderName,
      String timeLabel, SerializableRunnable onClick) {
    this.text = Objects.requireNonNull(text, "The text cannot be null");
    this.duration = duration != null ? duration : DEFAULT_DURATION;
    if (this.duration.isNegative() || this.duration.isZero()) {
      throw new IllegalArgumentException("The duration must be positive");
    }
    this.avatar = avatar;
    this.senderName = senderName;
    this.timeLabel = timeLabel;
    this.onClick = onClick;
  }
}
