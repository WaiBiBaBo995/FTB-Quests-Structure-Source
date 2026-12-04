// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.mixin;

import com.pureneko.ftbqs.client.DescriptionMediaEditor;
import com.pureneko.ftbqs.client.MediaActions;
import com.pureneko.ftbqs.media.MediaSpec;
import dev.ftb.mods.ftblibrary.client.gui.widget.MultilineTextBox;
import dev.ftb.mods.ftbquests.client.gui.MultilineTextEditorScreen;
import net.minecraft.client.gui.components.Whence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = MultilineTextEditorScreen.class, remap = false)
public abstract class MultilineTextEditorMixin implements DescriptionMediaEditor {
  @Shadow @Final private MultilineTextBox textBox;

  @Shadow
  private void insertAtEndOfLine(String text) {
    throw new AssertionError();
  }

  @Override
  public void ftbqs$openMedia(MediaSpec.Kind kind) {
    int cursor = textBox.cursorPos();
    MediaActions.editor(
        MediaSpec.defaults(kind),
        spec -> {
          // MediaActions restores this exact editor. Insert into its draft, not into the quest
          // itself.
          textBox.setFocused(true);
          textBox.seekCursor(Whence.ABSOLUTE, cursor);
          insertAtEndOfLine("\n" + spec.descriptionTag() + "\n");
        });
  }
}
