// src/shared/components/MarkdownView.tsx
import React from 'react';
import {
  View,
  Text,
  StyleSheet,
  TouchableOpacity,
  type TextStyle,
  type ViewStyle,
} from 'react-native';
import { COLORS } from '@presentation/theme/colors';
import MaterialIcons from 'react-native-vector-icons/MaterialIcons';

export type EditorFontFamily = 'sans' | 'serif' | 'mono' | 'casual';
export type EditorFontSize = 'sm' | 'md' | 'lg' | 'xl';

export const FONT_CONFIG: Record<
  EditorFontFamily,
  { label: string; fontFamily?: string | undefined; name: string }
> = {
  sans:   { label: 'Sans-Serif', fontFamily: undefined, name: 'Sans' },
  serif:  { label: 'Serif (Editorial)', fontFamily: 'serif', name: 'Serif' },
  mono:   { label: 'Monospace (Typewriter)', fontFamily: 'monospace', name: 'Mono' },
  casual: { label: 'Casual (Journal)', fontFamily: 'casual', name: 'Casual' },
};

export const SIZE_CONFIG: Record<EditorFontSize, { label: string; size: number; lineHeight: number }> = {
  sm: { label: 'Small', size: 14, lineHeight: 22 },
  md: { label: 'Medium', size: 16, lineHeight: 26 },
  lg: { label: 'Large', size: 18, lineHeight: 28 },
  xl: { label: 'X-Large', size: 20, lineHeight: 32 },
};

interface MarkdownViewProps {
  content: string;
  fontFamily?: EditorFontFamily;
  fontSize?: EditorFontSize;
  onImagePress?: (imageUriOrName: string) => void;
  style?: ViewStyle;
}

export function MarkdownView({
  content,
  fontFamily = 'sans',
  fontSize = 'md',
  onImagePress,
  style,
}: MarkdownViewProps) {
  const fontDef = FONT_CONFIG[fontFamily] || FONT_CONFIG.sans;
  const sizeDef = SIZE_CONFIG[fontSize] || SIZE_CONFIG.md;

  const baseTextStyle: TextStyle = {
    fontFamily: fontDef.fontFamily,
    fontSize: sizeDef.size,
    lineHeight: sizeDef.lineHeight,
    color: COLORS.onSurface,
  };

  const renderInline = (text: string): React.ReactNode => {
    // Regex matches bold (**), italic (*), strikethrough (~~), inline code (`), and hashtags (#tag)
    const tokenRegex = /(\*\*[^*]+\*\*|\*[^*]+\*|~~[^~]+~~|`[^`]+`|#[a-zA-Z0-9_\u00C0-\u017F]+)/g;
    const parts = text.split(tokenRegex);

    return parts.map((part, idx) => {
      if (!part) return null;

      // Bold: **text**
      if (part.startsWith('**') && part.endsWith('**') && part.length >= 4) {
        return (
          <Text key={idx} style={[baseTextStyle, styles.bold]}>
            {part.slice(2, -2)}
          </Text>
        );
      }

      // Italic: *text*
      if (part.startsWith('*') && part.endsWith('*') && part.length >= 2) {
        return (
          <Text key={idx} style={[baseTextStyle, styles.italic]}>
            {part.slice(1, -1)}
          </Text>
        );
      }

      // Strike: ~~text~~
      if (part.startsWith('~~') && part.endsWith('~~') && part.length >= 4) {
        return (
          <Text key={idx} style={[baseTextStyle, styles.strike]}>
            {part.slice(2, -2)}
          </Text>
        );
      }

      // Inline code: `code`
      if (part.startsWith('`') && part.endsWith('`') && part.length >= 2) {
        return (
          <Text key={idx} style={[baseTextStyle, styles.inlineCode]}>
            {part.slice(1, -1)}
          </Text>
        );
      }

      // Hashtag: #tag
      if (part.startsWith('#') && part.length > 1 && !part.includes(' ')) {
        return (
          <Text key={idx} style={[baseTextStyle, styles.hashtag]}>
            {part}
          </Text>
        );
      }

      return (
        <Text key={idx} style={baseTextStyle}>
          {part}
        </Text>
      );
    });
  };

  // Parse lines / blocks
  const lines = content.split('\n');
  const blocks: React.ReactNode[] = [];
  let inCodeBlock = false;
  let codeBlockLines: string[] = [];

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i] ?? '';
    const trimmed = line.trim();

    // Code block delimiters
    if (trimmed.startsWith('```')) {
      if (inCodeBlock) {
        // End code block
        blocks.push(
          <View key={`codeblock-${i}`} style={styles.codeBlock}>
            <Text style={styles.codeBlockText}>{codeBlockLines.join('\n')}</Text>
          </View>
        );
        codeBlockLines = [];
        inCodeBlock = false;
      } else {
        inCodeBlock = true;
      }
      continue;
    }

    if (inCodeBlock) {
      codeBlockLines.push(line);
      continue;
    }

    // Empty line
    if (!trimmed) {
      blocks.push(<View key={`spacer-${i}`} style={styles.emptyLine} />);
      continue;
    }

    // Heading 1: # Title
    if (trimmed.startsWith('# ')) {
      blocks.push(
        <Text
          key={`h1-${i}`}
          style={[
            baseTextStyle,
            styles.h1,
            fontDef.fontFamily ? { fontFamily: fontDef.fontFamily } : null,
          ]}
        >
          {trimmed.slice(2)}
        </Text>
      );
      continue;
    }

    // Heading 2: ## Subtitle
    if (trimmed.startsWith('## ')) {
      blocks.push(
        <Text
          key={`h2-${i}`}
          style={[
            baseTextStyle,
            styles.h2,
            fontDef.fontFamily ? { fontFamily: fontDef.fontFamily } : null,
          ]}
        >
          {trimmed.slice(3)}
        </Text>
      );
      continue;
    }

    // Heading 3: ### Section
    if (trimmed.startsWith('### ')) {
      blocks.push(
        <Text
          key={`h3-${i}`}
          style={[
            baseTextStyle,
            styles.h3,
            fontDef.fontFamily ? { fontFamily: fontDef.fontFamily } : null,
          ]}
        >
          {trimmed.slice(4)}
        </Text>
      );
      continue;
    }

    // Horizontal Rule: --- or ***
    if (trimmed === '---' || trimmed === '***' || trimmed === '___') {
      blocks.push(<View key={`hr-${i}`} style={styles.divider} />);
      continue;
    }

    // Blockquote: > text
    if (trimmed.startsWith('> ') || trimmed === '>') {
      const quoteText = trimmed.length > 2 ? trimmed.slice(2) : '';
      blocks.push(
        <View key={`quote-${i}`} style={styles.quoteWrap}>
          <View style={styles.quoteBar} />
          <Text style={[baseTextStyle, styles.quoteText]}>{renderInline(quoteText)}</Text>
        </View>
      );
      continue;
    }

    // Task list / Checkbox: - [ ] or - [x]
    if (trimmed.startsWith('- [ ] ') || trimmed.startsWith('- [x] ') || trimmed.startsWith('- [X] ')) {
      const isChecked = trimmed.startsWith('- [x] ') || trimmed.startsWith('- [X] ');
      const taskText = trimmed.slice(6);
      blocks.push(
        <View key={`task-${i}`} style={styles.taskRow}>
          <MaterialIcons
            name={isChecked ? 'check-box' : 'check-box-outline-blank'}
            size={18}
            color={isChecked ? COLORS.primary : COLORS.outline}
            style={styles.taskIcon}
          />
          <Text
            style={[
              baseTextStyle,
              styles.taskText,
              isChecked && styles.taskDone,
            ]}
          >
            {renderInline(taskText)}
          </Text>
        </View>
      );
      continue;
    }

    // Bullet List: - item or * item
    if (trimmed.startsWith('- ') || trimmed.startsWith('* ')) {
      const itemText = trimmed.slice(2);
      blocks.push(
        <View key={`bullet-${i}`} style={styles.listRow}>
          <View style={styles.bulletDot} />
          <Text style={[baseTextStyle, styles.listText]}>{renderInline(itemText)}</Text>
        </View>
      );
      continue;
    }

    // Numbered List: 1. item
    const numMatch = trimmed.match(/^(\d+)\.\s+(.*)$/);
    if (numMatch && numMatch[1] && numMatch[2] !== undefined) {
      const num = numMatch[1];
      const itemText = numMatch[2];
      blocks.push(
        <View key={`num-${i}`} style={styles.listRow}>
          <Text style={[baseTextStyle, styles.numLabel]}>{num}.</Text>
          <Text style={[baseTextStyle, styles.listText]}>{renderInline(itemText)}</Text>
        </View>
      );
      continue;
    }

    // Inline Image: ![caption](ref)
    const imgMatch = trimmed.match(/^!\[(.*?)\]\((.*?)\)$/);
    if (imgMatch && imgMatch[2]) {
      const caption = imgMatch[1] ?? '';
      const ref = imgMatch[2];

      blocks.push(
        <View key={`img-${i}`} style={styles.inlineImageContainer}>
          <View style={styles.imageFallback}>
            <MaterialIcons name="image" size={32} color={COLORS.outline} />
            <Text style={styles.imageFallbackText}>{caption || ref}</Text>
          </View>
          {caption ? (
            <Text style={styles.imageCaption}>{caption}</Text>
          ) : null}
        </View>
      );
      continue;
    }

    // Standard Paragraph
    blocks.push(
      <Text key={`p-${i}`} style={[baseTextStyle, styles.paragraph]}>
        {renderInline(line)}
      </Text>
    );
  }

  // Handle open code block if not closed
  if (inCodeBlock && codeBlockLines.length > 0) {
    blocks.push(
      <View key="unclosed-codeblock" style={styles.codeBlock}>
        <Text style={styles.codeBlockText}>{codeBlockLines.join('\n')}</Text>
      </View>
    );
  }

  return <View style={[styles.container, style]}>{blocks}</View>;
}

const styles = StyleSheet.create({
  container: {
    paddingVertical: 4,
  },
  paragraph: {
    marginBottom: 8,
  },
  bold: {
    fontWeight: '700',
    color: COLORS.primary,
  },
  italic: {
    fontStyle: 'italic',
  },
  strike: {
    textDecorationLine: 'line-through',
    color: COLORS.outline,
  },
  inlineCode: {
    fontFamily: 'monospace',
    backgroundColor: COLORS.surfaceContainerHighest,
    color: COLORS.secondary,
    paddingHorizontal: 4,
    paddingVertical: 1,
    borderRadius: 3,
    fontSize: 13,
  },
  hashtag: {
    color: COLORS.secondary,
    fontWeight: '600',
  },
  emptyLine: {
    height: 12,
  },
  h1: {
    fontSize: 24,
    fontWeight: '700',
    color: COLORS.primary,
    marginTop: 14,
    marginBottom: 8,
    letterSpacing: -0.3,
  },
  h2: {
    fontSize: 20,
    fontWeight: '700',
    color: COLORS.primary,
    marginTop: 12,
    marginBottom: 6,
  },
  h3: {
    fontSize: 17,
    fontWeight: '600',
    color: COLORS.onSurface,
    marginTop: 8,
    marginBottom: 4,
  },
  divider: {
    height: 1,
    backgroundColor: COLORS.outlineVariant + '35',
    marginVertical: 16,
  },
  quoteWrap: {
    flexDirection: 'row',
    marginVertical: 6,
    paddingVertical: 4,
    paddingRight: 8,
    backgroundColor: COLORS.surfaceContainerLow,
    borderRadius: 4,
  },
  quoteBar: {
    width: 3.5,
    backgroundColor: COLORS.secondary,
    borderRadius: 2,
    marginRight: 10,
  },
  quoteText: {
    flex: 1,
    fontStyle: 'italic',
    color: COLORS.onSurfaceVariant,
  },
  taskRow: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    marginVertical: 3,
  },
  taskIcon: {
    marginRight: 8,
    marginTop: 3,
  },
  taskText: {
    flex: 1,
  },
  taskDone: {
    textDecorationLine: 'line-through',
    color: COLORS.outline,
  },
  listRow: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    marginVertical: 3,
  },
  bulletDot: {
    width: 5,
    height: 5,
    borderRadius: 2.5,
    backgroundColor: COLORS.primary,
    marginTop: 10,
    marginRight: 10,
  },
  numLabel: {
    fontWeight: '600',
    color: COLORS.outline,
    marginRight: 8,
    minWidth: 16,
  },
  listText: {
    flex: 1,
  },
  codeBlock: {
    backgroundColor: COLORS.surfaceContainerHighest,
    padding: 12,
    borderRadius: 6,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
    marginVertical: 8,
  },
  codeBlockText: {
    fontFamily: 'monospace',
    fontSize: 13,
    color: COLORS.onSurface,
    lineHeight: 19,
  },
  inlineImageContainer: {
    marginVertical: 12,
    borderRadius: 8,
    overflow: 'hidden',
    backgroundColor: COLORS.surfaceContainerLow,
    borderWidth: 1,
    borderColor: COLORS.outlineVariant + '30',
  },
  inlineImage: {
    width: '100%',
    height: 220,
    borderRadius: 8,
  },
  imageFallback: {
    height: 140,
    justifyContent: 'center',
    alignItems: 'center',
    backgroundColor: COLORS.surfaceContainer,
  },
  imageFallbackText: {
    color: COLORS.outline,
    fontSize: 12,
    marginTop: 6,
  },
  imageCaption: {
    fontSize: 12,
    color: COLORS.outline,
    textAlign: 'center',
    paddingVertical: 6,
    fontStyle: 'italic',
  },
});
