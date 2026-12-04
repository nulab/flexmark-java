package com.vladsch.flexmark.parser.core.delimiter;

import com.vladsch.flexmark.ast.Text;
import com.vladsch.flexmark.util.sequence.BasedSequence;

import java.util.ArrayList;

/**
 * Opening bracket for links (<code>[</code>) or images (<code>![</code>).
 */
public class Bracket {
    final private Text node;
    final private int index;
    final private boolean image;

    /**
     * Previous bracket.
     */
    final private Bracket previous;

    /**
     * Previous delimiter (emphasis, etc) before this bracket.
     */
    final private Delimiter previousDelimiter;

    /**
     * Whether this bracket is allowed to form a link/image (also known as "active").
     */
    private boolean allowed = true;

    /**
     * Whether there is an unescaped bracket (opening or closing) anywhere after this opening bracket.
     * determined by next != null
     */
    private boolean bracketAfter = false;

    public boolean isAllowed() {
        return allowed;
    }

    public void setAllowed(boolean allowed) {
        this.allowed = allowed;
    }

    public boolean isBracketAfter() {
        return bracketAfter;
    }

    public void setBracketAfter(boolean bracketAfter) {
        this.bracketAfter = bracketAfter;
    }

    public Bracket getPrevious() {
        return previous;
    }

    public boolean isImage() {
        return image;
    }

    public Delimiter getPreviousDelimiter() {
        return previousDelimiter;
    }

    public int getStartIndex() {
        return index;
    }

    public int getEndIndex() {
        return image ? index + 2 : index + 1;
    }

    public Text getNode() {
        return node;
    }

    public static Bracket link(BasedSequence input, Text node, int index, Bracket previous, Delimiter previousDelimiter) {
        return new Bracket(input, node, index, previous, previousDelimiter, false);
    }

    public static Bracket image(BasedSequence input, Text node, int index, Bracket previous, Delimiter previousDelimiter) {
        return new Bracket(input, node, index, previous, previousDelimiter, true);
    }

    private Bracket(BasedSequence input, Text node, int index, Bracket previous, Delimiter previousDelimiter, boolean image) {
        this.node = node;
        this.index = index;
        this.image = image;
        this.previous = previous;
        this.previousDelimiter = previousDelimiter;
    }

    public boolean isStraddling(BasedSequence nodeChars) {
        // first see if we have any closers in our span
        int startOffset = nodeChars.getStartOffset();
        int endOffset = nodeChars.getEndOffset();
        Delimiter inner = previousDelimiter == null ? null : previousDelimiter.getNext();
        ArrayList<Delimiter> openers = new ArrayList<>();
        while (inner != null) {
            // delimiter indices are relative to the inline input, nodeChars offsets are absolute
            int innerOffset = inner.getInput().subSequence(inner.getStartIndex(), inner.getEndIndex()).getEndOffset();
            if (innerOffset >= endOffset) break;
            if (innerOffset >= startOffset && !inner.isMatched()) {
                // inside our region, delimiter runs that pair with each other inside the region do not straddle it
                Delimiter opener = inner.canClose() ? lastOpener(openers, inner.getDelimiterChar()) : null;
                if (opener != null) {
                    // runs of different lengths leave delimiters over, which could pair outside of the region
                    if (opener.getNumDelims() != inner.getNumDelims()) return true;
                    openers.remove(opener);
                } else {
                    if (!inner.canOpen()) return true;
                    openers.add(inner);
                }
            }
            inner = inner.getNext();
        }
        // an opener left unpaired in the region would pair outside of it
        return !openers.isEmpty();
    }

    private static Delimiter lastOpener(ArrayList<Delimiter> openers, char delimiterChar) {
        for (int i = openers.size(); i-- > 0; ) {
            if (openers.get(i).getDelimiterChar() == delimiterChar) {
                return openers.get(i);
            }
        }
        return null;
    }
}
