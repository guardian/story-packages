import $ from 'jquery';
import Article from 'models/collections/article';
import inject from 'test/utils/inject';
import * as wait from 'test/utils/wait';

describe('Trail rendering', function () {
    beforeEach(function (done) {
        this.article = new Article({
            id: 'article',
            meta: {
                headline: '<strong title="extra" onclick="alert(1)">Headline</strong>',
                trailText: '<em title="extra">Description</em><a href="https://example.com/" onclick="alert(1)"> link</a>'
            }
        });
        this.view = inject('<trail-widget params="context: $context"></trail-widget>');
        this.view.apply(this.article).then(() => wait.ms(50)).then(done).catch(done.fail);
    });

    afterEach(function () {
        this.view.dispose();
    });

    it('renders saved formatting and safe attributes without event handlers', function () {
        expect($('.element__headline').html()).toBe('<strong title="extra">Headline</strong>');
        expect($('.trailText').html()).toBe('<em title="extra">Description</em><a href="https://example.com/"> link</a>');
    });

    it('sanitizes updates and fallback fields without changing the model', function () {
        this.article.meta.headline('<b title="extra" onclick="alert(1)">Updated</b>');
        this.article.meta.trailText(undefined);
        this.article.fields.trailText('<i title="extra">Fallback</i><img alt="image" onerror="alert(1)">');

        expect($('.element__headline').html()).toBe('<b title="extra">Updated</b>');
        expect($('.trailText').html()).toBe('<i title="extra">Fallback</i><img alt="image">');
        expect(this.article.meta.headline()).toBe('<b title="extra" onclick="alert(1)">Updated</b>');
        expect(this.article.fields.trailText()).toBe('<i title="extra">Fallback</i><img alt="image" onerror="alert(1)">');
    });

    it('sanitizes fallback headlines and latest snap kickers', function () {
        this.article.meta.headline(undefined);
        this.article.fields.headline('<em title="extra">Fallback</em>');
        expect($('.element__headline').html()).toBe('<em title="extra">Fallback</em>');

        this.article.state.enableContentOverrides(false);
        this.article.meta.customKicker('<strong title="extra">Kicker</strong>');
        expect($('.element__headline').html()).toBe('{ <strong title="extra">Kicker</strong> }');
    });
});
