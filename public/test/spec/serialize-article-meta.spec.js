import Article from 'models/collections/article';
import Editor from 'models/article/editor';
import serialize from 'utils/serialize-article-meta';
import * as contentApi from 'modules/content-api';

describe('Serialize Article Meta', function () {
    beforeEach(function () {
        spyOn(contentApi, 'decorateItems');
    });

    it('trim and sanitize strings', function () {
        const article = new Article({
            meta: {
                headline: '   <script>\nalert("banana")\n</script>  Headline   with \t\n spaces  '
            }
        });

        expect(serialize(article)).toEqual({
            headline: 'Headline with spaces'
        });
    });

    it('preserves safe HTML and removes dangerous markup in metadata', function () {
        const article = new Article({
            meta: {
                headline: '<strong title="extra" onclick="alert(1)">Headline</strong><img alt="image" onerror="alert(1)">',
                trailText: '<em title="extra">Description</em><a href="https://example.com/"> link</a>',
                customKicker: '<b title="extra">Kicker</b>',
                byline: '<em>Writer</em>'
            }
        });

        expect(serialize(article)).toEqual({
            headline: '<strong title="extra">Headline</strong><img alt="image">',
            trailText: '<em title="extra">Description</em><a href="https://example.com/"> link</a>',
            customKicker: '<b title="extra">Kicker</b>',
            byline: '<em>Writer</em>'
        });
    });

    it('preserves escaped Open Graph text across repeated serialization', function () {
        const article = new Article({
            meta: {headline: '&lt;strong&gt;Headline&lt;/strong&gt; &amp; text'}
        });
        const saved = serialize(article);
        expect(saved.headline).toBe('&lt;strong&gt;Headline&lt;/strong&gt; &amp; text');
        expect(serialize(new Article({meta: saved}))).toEqual(saved);
    });

    it('sanitizes an edited value when it is serialized', function () {
        const article = new Article({meta: {}});
        const editor = Editor.create({key: 'headline', type: 'text', label: 'headline', editable: true}, article, []);
        editor.writeText('<b title="extra" onclick="alert(1)">Edited</b>');
        expect(article.meta.headline()).toBe('<b title="extra" onclick="alert(1)">Edited</b>');
        expect(serialize(article)).toEqual({headline: '<b title="extra">Edited</b>'});
        editor.dispose();
    });

    it('preserves URL and structural metadata without HTML encoding', function () {
        const article = new Article({
            meta: {
                href: 'https://example.com/?first=1&second=2',
                imageSrc: 'https://example.com/image?width=1&height=2',
                imageSrcOrigin: 'https://example.com/origin?first=1&second=2',
                snapUri: 'section/topic',
                snapType: 'link'
            }
        });

        expect(serialize(article)).toEqual({
            href: 'https://example.com/?first=1&second=2',
            imageSrc: 'https://example.com/image?width=1&height=2',
            imageSrcOrigin: 'https://example.com/origin?first=1&second=2',
            snapUri: 'section/topic',
            snapType: 'link'
        });
    });

    it('ignores values equal to their default', function () {
        const article = new Article({
            meta: {
                showQuotedHeadline: true,
                headline: 'meta defaults'
            },
            webUrl: 'something',
            fields: {
                headline: 'headline from CAPI'
            },
            frontsMeta: {
                defaults: {
                    showQuotedHeadline: true
                }
            },
            group: {}
        }, true);

        expect(serialize(article)).toEqual({
            headline: 'meta defaults'
        });
    });

    it('ignores values equal to the overridden field', function () {
        const article = new Article({
            meta: {
                trailText: 'trail text',
                headline: 'same trail text as CAPI'
            },
            webUrl: 'something',
            fields: {
                headline: 'headline from CAPI',
                trailText: 'trail text'
            }
        }, true);

        expect(serialize(article)).toEqual({
            headline: 'same trail text as CAPI'
        });
    });

    it('converts number to strings', function () {
        const article = new Article({
            meta: {
                imageSrcWidth: 100
            }
        });

        expect(serialize(article)).toEqual({
            imageSrcWidth: '100'
        });
    });

    it('serializes supporting links', function () {
        const article = new Article({
            group: {},
            meta: {
                supporting: [{
                    id: 'first'
                }, {
                    id: 'second'
                }]
            }
        });

        expect(serialize(article)).toEqual({
            supporting: [{ id: 'first' }, { id: 'second' }]
        });
    });

    it('sanitizes supporting link metadata', function () {
        const article = new Article({
            group: {},
            meta: {supporting: [{
                id: 'first',
                meta: {headline: '<strong title="extra" onclick="alert(1)">Supporting</strong>'}
            }]}
        });

        expect(serialize(article)).toEqual({
            supporting: [{id: 'first', meta: {headline: '<strong title="extra">Supporting</strong>'}}]
        });
    });

    it('ignore empty meta data', function () {
        const article = new Article({
            meta: {
                headline: 'headline from CAPI'
            },
            webUrl: 'anywhere',
            fields: {
                headline: 'headline from CAPI'
            }
        }, true);

        expect(serialize(article)).toBeUndefined();
    });
});
