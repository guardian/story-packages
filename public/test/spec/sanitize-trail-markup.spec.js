import sanitizeTrailMarkup from 'utils/sanitize-trail-markup';
import DOMPurify from 'dompurify';

describe('Trail markup', function () {
    it('preserves HTML formatting and safe attributes', function () {
        expect(sanitizeTrailMarkup('<b title="extra">Bold</b> <span class="note">Note</span>' +
            '<a href="https://example.com/">Link</a>'))
            .toBe('<b title="extra">Bold</b> <span class="note">Note</span>' +
                '<a href="https://example.com/">Link</a>');
    });

    it('removes dangerous markup and preserves escaped text', function () {
        expect(sanitizeTrailMarkup('<script>alert(1)</script><img src="x" onerror="alert(1)">' +
            '<a href="javascript:alert(1)" onclick="alert(1)">Link</a>' +
            '<svg><circle onload="alert(1)"></circle></svg> &lt;em&gt;'))
            .toBe('<img src="x"><a>Link</a> &lt;em&gt;');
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
