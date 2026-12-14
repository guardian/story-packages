import sanitizeTrailMarkup from 'utils/sanitize-trail-markup';

export default function(s) {
    return typeof s === 'string' ? sanitizeTrailMarkup(s) : s;
}
