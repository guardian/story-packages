import openGraph from 'utils/open-graph';
import * as mockjax from 'test/utils/mockjax';

describe('Open Graph', function () {
    beforeEach(function () {
        this.scope = mockjax.scope();
    });
    afterEach(function () {
        this.scope.clear();
    });

    it('fetches metadata using an encoded URL', function (done) {
        const url = 'https://example.com/page?one=1&two=2#part';
        this.scope({
            url: '/api/open-graph?url=' + encodeURIComponent(url),
            status: 200,
            responseText: {title: 'Title', description: 'Description', siteName: 'Example'}
        });

        openGraph(url).then(response => {
            expect(response).toEqual({title: 'Title', description: 'Description', siteName: 'Example'});
        }).then(done).catch(done.fail);
    });

    it('preserves metadata as text in rich-text fields', function (done) {
        this.scope({
            url: '/api/open-graph*',
            responseText: {
                title: '<strong>Headline</strong> & "quotes"',
                description: '<em>Description</em> &lt;literal&gt; \'quoted\'',
                siteName: 'Example'
            }
        });

        openGraph('https://example.com/').then(response => {
            expect(response.title).toBe('&lt;strong&gt;Headline&lt;/strong&gt; &amp; "quotes"');
            expect(response.description).toBe('&lt;em&gt;Description&lt;/em&gt; &amp;lt;literal&amp;gt; \'quoted\'');
        }).then(done).catch(done.fail);
    });

    it('handles missing metadata', function (done) {
        this.scope({
            url: '/api/open-graph*',
            responseText: {title: null, description: null, siteName: null}
        });

        openGraph('https://theguardian.com/').then(response => {
            expect(response).toEqual({title: undefined});
        }).then(done).catch(done.fail);
    });

    it('handles failures', function (done) {
        this.scope({url: '/api/open-graph*', status: 404});

        openGraph('https://example.com/')
        .then(done.fail)
        .catch(error => {
            expect(error.message).toMatch(/unable to fetch/i);
            done();
        });
    });
});
