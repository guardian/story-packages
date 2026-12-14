import sanitizeTrailMarkup from 'utils/sanitize-trail-markup';
import DOMPurify from 'dompurify';

describe('Trail markup', function () {
    it('preserves supported formatting and removes attributes', function () {
        expect(sanitizeTrailMarkup('<b title="extra">Bold</b> <em>emphasis</em><br>'))
            .toBe('<b>Bold</b> <em>emphasis</em><br>');
    });

    it('removes unsupported elements and preserves escaped text', function () {
        expect(sanitizeTrailMarkup('<img alt="image"><a href="https://example.com/">Link</a> &lt;em&gt;'))
            .toBe('Link &lt;em&gt;');
        expect(sanitizeTrailMarkup(undefined)).toBe('');
    });

    it('falls back to escaped text if sanitization is unsupported', function () {
        const supported = DOMPurify.isSupported;
        try {
            DOMPurify.isSupported = false;
            expect(sanitizeTrailMarkup('<b>Headline</b>')).toBe('&lt;b&gt;Headline&lt;/b&gt;');
        } finally {
            DOMPurify.isSupported = supported;
        }
    });
});
