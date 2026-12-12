package org.telegram.messenger.utils;

import android.text.Spanned;
import android.text.TextUtils;

import org.telegram.utils.code.highlight.CodeHighlighting;
import org.telegram.ui.Components.AnimatedEmojiSpan;
import org.telegram.ui.Components.QuoteSpan;
import org.telegram.ui.Components.TextStyleSpan;
import org.telegram.ui.Components.TextPaintUrlSpan;
import org.telegram.ui.Components.URLSpanMono;
import org.telegram.ui.Components.URLSpanReplacement;

public class CustomHtml {

    private CustomHtml() { }

    /** Copy-only metadata for Instant View. It must not change article rendering. */
    public static final class ArticleStyle {
        public final int flags;
        public final boolean quote;
        // null means inline formatting; empty means a preformatted block without a language.
        public final String codeLanguage;

        public ArticleStyle(int flags, boolean quote) {
            this(flags, quote, null);
        }

        public ArticleStyle(int flags, boolean quote, String codeLanguage) {
            this.flags = flags;
            this.quote = quote;
            this.codeLanguage = codeLanguage;
        }
    }

    public static String toHtml(Spanned text) {
        if (text.getSpans(0, text.length(), ArticleStyle.class).length != 0
                || text.getSpans(0, text.length(), TextPaintUrlSpan.class).length != 0) {
            return articleToHtml(text);
        }
        StringBuilder out = new StringBuilder();
        toHTML_0_wrapQuote(out, text, 0, text.length());
        return out.toString();
    }

    private static String articleToHtml(Spanned text) {
        StringBuilder out = new StringBuilder("<origram-article>");
        boolean quoteOpen = false;
        String openCodeLanguage = null;
        int end = text.length();
        for (int i = 0, next; i < end; i = next) {
            next = text.nextSpanTransition(i, end, ArticleStyle.class);
            next = text.nextSpanTransition(i, next, TextPaintUrlSpan.class);
            next = text.nextSpanTransition(i, next, TextStyleSpan.class);
            next = text.nextSpanTransition(i, next, AnimatedEmojiSpan.class);
            TextStyleSpan.TextStyleRun run = new TextStyleSpan.TextStyleRun();
            boolean quote = false;
            String codeLanguage = null;
            for (ArticleStyle span : text.getSpans(i, next, ArticleStyle.class)) {
                run.flags |= span.flags;
                quote |= span.quote;
                if (span.codeLanguage != null) codeLanguage = span.codeLanguage;
            }
            for (TextStyleSpan span : text.getSpans(i, next, TextStyleSpan.class)) {
                if (span.getTextStyleRun() != null) {
                    run.flags |= span.getTextStyleRun().flags;
                }
            }
            if (openCodeLanguage != null && (!TextUtils.equals(openCodeLanguage, codeLanguage) || quoteOpen != quote)) {
                out.append("</pre>");
                openCodeLanguage = null;
            }
            if (quoteOpen != quote) {
                out.append(quote ? "<blockquote>" : "</blockquote>");
                quoteOpen = quote;
            }
            if (codeLanguage != null && openCodeLanguage == null) {
                out.append("<pre");
                if (!codeLanguage.isEmpty()) out.append(" lang=\"").append(TextUtils.htmlEncode(codeLanguage)).append("\"");
                out.append('>');
                openCodeLanguage = codeLanguage;
            }
            run.flags &= ~TextStyleSpan.FLAG_STYLE_URL;
            if (codeLanguage != null) run.flags &= ~TextStyleSpan.FLAG_STYLE_MONO;
            textStyleSpanBegin(run, out);
            String url = null;
            int linkLength = Integer.MAX_VALUE;
            for (TextPaintUrlSpan span : text.getSpans(i, next, TextPaintUrlSpan.class)) {
                int length = text.getSpanEnd(span) - text.getSpanStart(span);
                if (!TextUtils.isEmpty(span.getUrl()) && length < linkLength) {
                    url = span.getUrl();
                    linkLength = length;
                }
            }
            if (url != null) out.append("<a href=\"").append(TextUtils.htmlEncode(url)).append("\">");
            toHTML_6_wrapAnimatedEmoji(out, text, i, next, true);
            if (url != null) out.append("</a>");
            textStyleSpanEnd(run, out);
        }
        if (openCodeLanguage != null) out.append("</pre>");
        if (quoteOpen) out.append("</blockquote>");
        return out.append("</origram-article>").toString();
    }

    private static void toHTML_0_wrapQuote(StringBuilder out, Spanned text, int start, int end) {

        int next;
        for (int i = start; i < end; i = next) {
            next = text.nextSpanTransition(i, end, QuoteSpan.class);
            if (next < 0) {
                next = end;
            }
            final QuoteSpan[] spans = text.getSpans(i, next, QuoteSpan.class);

            if (spans != null) {
                for (int j = 0; j < spans.length; ++j) {
                    out.append(spans[j].isCollapsing ? "<blockquote collapsed>" : "<blockquote>");
                }
            }

            toHTML_1_wrapTextStyle(out, text, i, next);

            if (spans != null) {
                for (int j = spans.length - 1; j >= 0; --j) {
                    out.append("</blockquote>");
                }
            }
        }
    }

    private static void textStyleSpanBegin(TextStyleSpan.TextStyleRun run, StringBuilder out) {
        if (run == null) return;
        if ((run.flags & (TextStyleSpan.FLAG_STYLE_SPOILER | TextStyleSpan.FLAG_STYLE_SPOILER_REVEALED)) > 0) {
            out.append("<spoiler>");
        }
        if ((run.flags & TextStyleSpan.FLAG_STYLE_BOLD) > 0) {
            out.append("<b>");
        }
        if ((run.flags & TextStyleSpan.FLAG_STYLE_ITALIC) > 0) {
            out.append("<i>");
        }
        if ((run.flags & TextStyleSpan.FLAG_STYLE_UNDERLINE) > 0) {
            out.append("<u>");
        }
        if ((run.flags & TextStyleSpan.FLAG_STYLE_STRIKE) > 0) {
            out.append("<s>");
        }
        if ((run.flags & TextStyleSpan.FLAG_STYLE_MONO) > 0) {
            out.append("<code>");
        }
        if ((run.flags & TextStyleSpan.FLAG_STYLE_URL) > 0) {
            if (run.urlEntity != null) {
                out.append("<a href=\"").append(run.urlEntity.url).append("\">");
            }
        }
    }

    private static void textStyleSpanEnd(TextStyleSpan.TextStyleRun run, StringBuilder out) {
        if (run == null) return;
        if ((run.flags & TextStyleSpan.FLAG_STYLE_URL) > 0 && run != null && run.urlEntity != null) {
            out.append("</a>");
        }
        if ((run.flags & TextStyleSpan.FLAG_STYLE_MONO) > 0) {
            out.append("</code>");
        }
        if ((run.flags & TextStyleSpan.FLAG_STYLE_STRIKE) > 0) {
            out.append("</s>");
        }
        if ((run.flags & TextStyleSpan.FLAG_STYLE_UNDERLINE) > 0) {
            out.append("</u>");
        }
        if ((run.flags & TextStyleSpan.FLAG_STYLE_ITALIC) > 0) {
            out.append("</i>");
        }
        if ((run.flags & TextStyleSpan.FLAG_STYLE_BOLD) > 0) {
            out.append("</b>");
        }
        if ((run.flags & (TextStyleSpan.FLAG_STYLE_SPOILER | TextStyleSpan.FLAG_STYLE_SPOILER_REVEALED)) > 0) {
            out.append("</spoiler>");
        }
    }

    private static void toHTML_1_wrapTextStyle(StringBuilder out, Spanned text, int start, int end) {
        int next;
        for (int i = start; i < end; i = next) {
            next = text.nextSpanTransition(i, end, TextStyleSpan.class);
            if (next < 0) {
                next = end;
            }
            final TextStyleSpan[] spans = text.getSpans(i, next, TextStyleSpan.class);

            if (spans != null) {
                for (int j = 0; j < spans.length; ++j) {
                    Object spanObject = spans[j];
                    if (spanObject != null) {
                        final TextStyleSpan span = (TextStyleSpan) spanObject;
                        textStyleSpanBegin(span.getTextStyleRun(), out);
                    } else if (spanObject instanceof URLSpanMono) {
                        out.append("<pre>");
                    }
                }
            }

            toHTML_2_wrapURLReplacements(out, text, i, next);

            if (spans != null) {
                for (int j = 0; j < spans.length; ++j) {
                    TextStyleSpan spanObject = spans[j];
                    if (spanObject != null) {
                        final TextStyleSpan span = (TextStyleSpan) spanObject;
                        textStyleSpanEnd(span.getTextStyleRun(), out);
                    }
                }
            }
        }
    }

    private static void toHTML_2_wrapURLReplacements(StringBuilder out, Spanned text, int start, int end) {
        int next;
        for (int i = start; i < end; i = next) {
            next = text.nextSpanTransition(i, end, URLSpanReplacement .class);
            if (next < 0) {
                next = end;
            }
            final URLSpanReplacement[] spans = text.getSpans(i, next, URLSpanReplacement.class);

            if (spans != null) {
                for (int j = 0; j < spans.length; ++j) {
                    final URLSpanReplacement span = spans[j];
                    textStyleSpanBegin(span.getTextStyleRun(), out);
                    out.append("<a href=\"").append(span.getURL()).append("\">");
                }
            }

            toHTML_3_wrapMonoscape(out, text, i, next);

            if (spans != null) {
                for (int j = 0; j < spans.length; ++j) {
                    final URLSpanReplacement span = spans[j];
                    out.append("</a>");
                    textStyleSpanEnd(span.getTextStyleRun(), out);
                }
            }
        }
    }

    private static void toHTML_3_wrapMonoscape(StringBuilder out, Spanned text, int start, int end) {

        int next;
        for (int i = start; i < end; i = next) {
            next = text.nextSpanTransition(i, end, URLSpanMono.class);
            if (next < 0) {
                next = end;
            }
            URLSpanMono[] spans = text.getSpans(i, next, URLSpanMono.class);

            if (spans != null) {
                for (int j = 0; j < spans.length; ++j) {
                    URLSpanMono span = spans[j];
                    if (span != null) {
                        out.append("<pre>");
                    }
                }
            }

            toHTML_4_wrapMonoscape2(out, text, i, next);

            if (spans != null) {
                for (int j = 0; j < spans.length; ++j) {
                    URLSpanMono span = spans[j];
                    if (span != null) {
                        out.append("</pre>");
                    }
                }
            }
        }
    }

    private static void toHTML_4_wrapMonoscape2(StringBuilder out, Spanned text, int start, int end) {

        int next;
        for (int i = start; i < end; i = next) {
            next = text.nextSpanTransition(i, end, CodeHighlighting.Span.class);
            if (next < 0) {
                next = end;
            }
            CodeHighlighting.Span[] spans = text.getSpans(i, next, CodeHighlighting.Span.class);

            if (spans != null) {
                for (int j = 0; j < spans.length; ++j) {
                    CodeHighlighting.Span span = spans[j];
                    if (span != null) {
                        if (TextUtils.isEmpty(span.lng)) {
                            out.append("<pre>");
                        } else {
                            out.append("<pre lang=\"").append(span.lng).append("\">");
                        }
                    }
                }
            }

            toHTML_6_wrapAnimatedEmoji(out, text, i, next);

            if (spans != null) {
                for (int j = 0; j < spans.length; ++j) {
                    CodeHighlighting.Span span = spans[j];
                    if (span != null) {
                        out.append("</pre>");
                    }
                }
            }
        }
    }

    private static void toHTML_6_wrapAnimatedEmoji(StringBuilder out, Spanned text, int start, int end) {
        toHTML_6_wrapAnimatedEmoji(out, text, start, end, false);
    }

    private static void toHTML_6_wrapAnimatedEmoji(StringBuilder out, Spanned text, int start, int end, boolean exactWhitespace) {
        int next;
        for (int i = start; i < end; i = next) {
            next = text.nextSpanTransition(i, end, AnimatedEmojiSpan.class);
            if (next < 0) {
                next = end;
            }
            AnimatedEmojiSpan[] spans = text.getSpans(i, next, AnimatedEmojiSpan.class);

            if (spans != null) {
                for (int j = 0; j < spans.length; ++j) {
                    AnimatedEmojiSpan span = spans[j];
                    if (span != null && !span.standard) {
                        out.append("<animated-emoji data-document-id=\"" + span.documentId + "\">");
                    }
                }
            }

            toHTML_7_withinStyle(out, text, i, next, exactWhitespace);

            if (spans != null) {
                for (int j = 0; j < spans.length; ++j) {
                    AnimatedEmojiSpan span = spans[j];
                    if (span != null && !span.standard) {
                        out.append("</animated-emoji>");
                    }
                }
            }
        }
    }

    private static void toHTML_7_withinStyle(StringBuilder out, CharSequence text, int start, int end, boolean exactWhitespace) {
        for (int i = start; i < end; i++) {
            char c = text.charAt(i);

            if (c == '\n') {
                out.append("<br>");
            } else if (exactWhitespace && c == ' ') {
                out.append("&nbsp;");
            } else if (exactWhitespace && c == '\t') {
                // A figure space survives Android Html's whitespace collapsing.
                // The plain clipboard text is used to restore the original tab.
                out.append("&#8199;");
            } else if (c == '<') {
                out.append("&lt;");
            } else if (c == '>') {
                out.append("&gt;");
            } else if (c == '&') {
                out.append("&amp;");
            } else if (c >= 0xD800 && c <= 0xDFFF) {
                if (c < 0xDC00 && i + 1 < end) {
                    char d = text.charAt(i + 1);
                    if (d >= 0xDC00 && d <= 0xDFFF) {
                        i++;
                        int codepoint = Character.toCodePoint(c, d);
                        out.append("&#").append(codepoint).append(";");
                    }
                }
            } else if (c > 0x7E || c < ' ') {
                out.append("&#").append((int) c).append(";");
            } else if (c == ' ') {
                while (i + 1 < end && text.charAt(i + 1) == ' ') {
                    out.append("&nbsp;");
                    i++;
                }

                out.append(' ');
            } else {
                out.append(c);
            }
        }
    }
}
