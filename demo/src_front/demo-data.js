/* Edit the demo catalog here. Every price is an integer number of VND. */
const DemoSeed = (() => {
    const profile = { id: 1, firstName: 'Demo', lastName: 'Customer', email: 'demo@example.com', role: 'ROLE_ADMIN' };
    const address = { firstName: 'Demo', lastName: 'Customer', streetAddress: '1 Demo Street', city: 'Hanoi', province: 'Hanoi', zipCode: '100000', mobile: '0900000000' };
    const catalog = [
        ['Steam Wallet Việt Nam', 'Gaming', 'Steam.webp', 100000, 95000, [['100.000 VND', 12, 100000, 95000], ['500.000 VND', 8, 500000, 475000], ['1.000.000 VND', 0, 1000000, 950000]]],
        ['PlayStation Store Card', 'Gaming', 'PlayStation.webp', 600000, 550000],
        ['Xbox Gift Card', 'Gaming', 'Xbox.webp', 500000, 475000],
        ['Nintendo eShop Card', 'Gaming', 'Nitendo.webp', 500000, 480000],
        ['Roblox Gift Card', 'Gaming', 'Roblox.webp', 250000, 230000],
        ['Minecraft Java & Bedrock', 'Gaming', 'Minecraft.png', 750000, 699000],
        ['PUBG UC Top-up', 'Gaming', 'Pubg.jpg', 150000, 135000, [['325 UC', 20, 150000, 135000], ['660 UC', 15, 300000, 270000]]],
        ['Genshin Genesis Crystals', 'Gaming', 'Genshin Impact.webp', 120000, 115000],
        ['Valorant Points', 'Gaming', 'Valorant.webp', 250000, 235000],
        ['Free Fire Diamonds', 'Gaming', 'Free Fire.webp', 100000, 90000],
        ['Mobile Legends Diamonds', 'Gaming', 'Mobile Legend.webp', 200000, 185000],
        ['Steam Wallet USD', 'Gaming', 'Steam.webp', 500000, 480000, [['20 USD', 10, 500000, 480000], ['50 USD', 6, 1250000, 1200000]]],
        ['Skin & Weapon Voucher', 'Vouchers', 'Skin &Weapons.webp', 450000, 320000],
        ['Battle Pass Voucher', 'Vouchers', 'BattlePass.jpg', 350000, 280000],
        ['Rare Drops Voucher', 'Vouchers', 'RareDrops.webp', 500000, 390000],
        ['Rank Boost Session', 'Services', 'RankBoost.webp', 580000, 420000],
        ['Artifact Farming Session', 'Services', 'Farming.webp', 440000, 300000],
        ['Quest & Mission Session', 'Services', 'Quest&Mission.webp', 390000, 270000],
        ['Leveling & Carry Session', 'Services', 'LevelUp.jpg', 530000, 370000],
        ['Netflix Gift Card', 'Streaming', 'testing.png', 250000, 240000],
        ['Spotify Premium Card', 'Streaming', 'testing.png', 100000, 95000],
        ['Shopping Gift Voucher', 'Shopping', 'testing.png', 1000000, 970000]
    ];
    const clone = value => JSON.parse(JSON.stringify(value));
    function create() {
        const now = Date.now();
        const products = catalog.map(([title, category, image, price, discountedPrice, options], index) => {
            const sizes = (options || []).map(([name, quantity, price, discountedPrice]) => ({ name, quantity, price, discountedPrice }));
            const customer = { id: 2, firstName: 'Sample', lastName: 'Shopper' };
            return {
                id: index + 1, title, brand: title.split(' ')[0], category: { name: category }, color: '',
                price, discountedPrice, discountedPercent: Math.round((1 - discountedPrice / price) * 100),
                quantity: sizes.length ? sizes.reduce((sum, s) => sum + s.quantity, 0) : 30,
                sizes, imageUrl: 'product_images/' + image,
                description: `${title}: a sample ${category.toLowerCase()} product for the GiftCards demonstration.\nChoose an option, add it to your cart, and place a simulated order. No real code, service, or payment is issued.`,
                ratings: [{ id: index + 1, user: customer, rating: index % 3 ? 5 : 4 }], numRatings: 1,
                reviews: [{ id: index + 1, user: customer, review: 'Sample review: the checkout flow was easy to follow.', createdAt: new Date(now - 864e5 * 3).toISOString() }]
            };
        });
        const orders = ['DELIVERED', 'SHIPPED', 'CONFIRMED', 'PENDING', 'CANCELLED'].map((status, i) => {
            const p = products[i + 1];
            return {
                id: i + 1, orderStatus: status, user: clone(profile), shippingAddress: clone(address),
                orderDate: new Date(now - (6 - i) * 864e5).toISOString(),
                orderItems: [{ id: i + 1, product: clone(p), size: '', quantity: 1, price: p.price, discountedPrice: p.discountedPrice }],
                totalPrice: p.price, totalDiscountedPrice: p.discountedPrice, discount: p.price - p.discountedPrice, totalItem: 1,
                paymenDetails: { status: status === 'CANCELLED' ? 'CANCELLED (DEMO)' : 'SIMULATED' }, inventoryReserved: false
            };
        });
        return { version: 1, profile: clone(profile), products, orders, cart: [], favorites: [], seq: { product: products.length, order: orders.length, cart: 0, review: products.length, rating: products.length, orderitem: orders.length } };
    }
    return { create, address, pageSize: 8 };
})();
