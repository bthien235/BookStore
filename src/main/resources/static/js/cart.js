$(document).ready(function () {
    $('.quantity').change(function () {
        let quantity = $(this).val();
        let id = $(this).attr('data-id');
        $.ajax({
            url: '/cart/updateCart/' + id + '/' + quantity,
            type: 'GET',
            headers: {
                'X-Requested-With': 'XMLHttpRequest'
            },
            success: function (data) {
                if (data && data.message && (data.adjusted || data.success === false)) {
                    alert(data.message);
                }
                location.reload();
            },
            error: function (xhr) {
                let response = xhr.responseJSON;
                if (response && response.message) {
                    alert(response.message);
                } else {
                    alert('Không thể cập nhật số lượng. Vui lòng thử lại.');
                }
                location.reload();
            }
        });
    });
});
