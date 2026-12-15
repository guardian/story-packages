import DOMPurify from 'dompurify';
import _ from 'underscore';

const options = {
    USE_PROFILES: {html: true}
};

export default function sanitizeTrailMarkup(value) {
    if (typeof value !== 'string') {
        return '';
    }
    return DOMPurify.isSupported ? DOMPurify.sanitize(value, options) : _.escape(value);
}
