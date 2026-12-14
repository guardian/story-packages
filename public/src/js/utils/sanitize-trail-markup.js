import DOMPurify from 'dompurify';
import _ from 'underscore';

const options = {
    ALLOWED_TAGS: ['b', 'strong', 'i', 'em', 'u', 's', 'sup', 'sub', 'br'],
    ALLOWED_ATTR: [],
    ALLOW_DATA_ATTR: false,
    ALLOW_ARIA_ATTR: false
};

export default function sanitizeTrailMarkup(value) {
    if (typeof value !== 'string') {
        return '';
    }
    return DOMPurify.isSupported ? DOMPurify.sanitize(value, options) : _.escape(value);
}

export function sanitizePlainText(value) {
    if (typeof value !== 'string') {
        return '';
    }
    return DOMPurify.isSupported ?
        DOMPurify.sanitize(value, {ALLOWED_TAGS: [], ALLOWED_ATTR: []}) : _.escape(value);
}
