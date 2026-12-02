package com.example.security

object SimulationExamHtml {
    const val BASE_URL = "https://simulasi.examguard.local/"

    val CONTENT: String = """
        <!DOCTYPE html>
        <html lang="id">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <title>Ujian Simulasi CBT — ExamGuard</title>
          <style>
            * { box-sizing: border-box; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
            body { margin: 0; padding: 18px; background: #F4F7FA; color: #0F172A; line-height: 1.5; }
            .banner {
              background: linear-gradient(135deg, #0F294A 0%, #1D4273 100%);
              color: #FFFFFF; padding: 20px; border-radius: 16px; margin-bottom: 18px;
              box-shadow: 0 8px 20px rgba(15, 41, 74, 0.16);
            }
            .badge {
              display: inline-block; background: rgba(16, 185, 129, 0.2); color: #A7F3D0;
              border: 1px solid rgba(16, 185, 129, 0.45); padding: 4px 10px;
              border-radius: 999px; font-size: 11px; font-weight: 700; letter-spacing: 0.6px;
            }
            h1 { margin: 10px 0 6px; font-size: 20px; }
            .sub { margin: 0; font-size: 13px; color: #CBD5E1; }
            .card {
              background: #FFFFFF; border-radius: 16px; padding: 18px; margin-bottom: 14px;
              border: 1px solid #E2E8F0;
            }
            .q-num { font-size: 12px; font-weight: 700; color: #0E9F6E; text-transform: uppercase; margin-bottom: 6px; }
            .q-text { font-size: 15px; font-weight: 600; margin: 0 0 12px; }
            label.opt {
              display: flex; align-items: center; gap: 10px; padding: 11px 12px; margin-bottom: 8px;
              border: 1.5px solid #E2E8F0; border-radius: 12px; cursor: pointer; font-size: 14px;
              transition: all 0.15s ease;
            }
            label.opt:has(input:checked) { border-color: #0F294A; background: #EEF4FC; font-weight: 600; }
            input[type="radio"] { accent-color: #0F294A; transform: scale(1.15); }
            .actions { display: flex; flex-direction: column; gap: 10px; margin-top: 16px; }
            button.primary {
              width: 100%; background: #0E9F6E; color: #FFF; border: none; border-radius: 14px;
              padding: 15px; font-size: 15px; font-weight: 700; cursor: pointer;
            }
            .test-box {
              background: #FEF3C7; border: 1px solid #F59E0B; border-radius: 14px;
              padding: 14px; margin-top: 14px; font-size: 13px; color: #78350F;
            }
            .test-links { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; }
            a.danger-link {
              display: inline-block; background: #DC2626; color: #FFF; text-decoration: none;
              padding: 8px 12px; border-radius: 10px; font-size: 12px; font-weight: 600;
            }
            #resultBox {
              display: none; background: #D1FAE5; border: 1.5px solid #10B981; color: #064E3B;
              padding: 16px; border-radius: 14px; margin-top: 14px; font-weight: 600;
            }
          </style>
        </head>
        <body>
          <div class="banner">
            <span class="badge">MODE UJI COBA KEAMANAN</span>
            <h1>Simulasi Ujian Online CBT</h1>
            <p class="sub">Gunakan halaman ini untuk menguji kunci layar, blokir tombol navigasi, anti-screenshot, dan proteksi domain.</p>
          </div>

          <form id="examForm">
            <div class="card">
              <div class="q-num">Soal 1 dari 3</div>
              <p class="q-text">Apa fungsi utama fitur Kunci Layar (Screen Pinning / Lock Task Mode) pada ExamGuard?</p>
              <label class="opt"><input type="radio" name="q1" value="a" /> Mengubah warna tampilan ujian</label>
              <label class="opt"><input type="radio" name="q1" value="b" /> Mencegah peserta membuka aplikasi lain selama ujian berlangsung</label>
              <label class="opt"><input type="radio" name="q1" value="c" /> Menghapus seluruh file di perangkat</label>
            </div>

            <div class="card">
              <div class="q-num">Soal 2 dari 3</div>
              <p class="q-text">Bagaimana cara sah untuk keluar dari sesi ujian yang sedang terkunci?</p>
              <label class="opt"><input type="radio" name="q2" value="a" /> Menekan tombol Home berulang kali</label>
              <label class="opt"><input type="radio" name="q2" value="b" /> Membuka mode layar belah (Split-Screen)</label>
              <label class="opt"><input type="radio" name="q2" value="c" /> Memasukkan 6 digit PIN Pengawas pada tombol Keluar</label>
            </div>

            <div class="card">
              <div class="q-num">Soal 3 dari 3</div>
              <p class="q-text">Apa yang terjadi jika peserta mencoba meninggalkan aplikasi saat ujian aktif?</p>
              <label class="opt"><input type="radio" name="q3" value="a" /> Sistem mencatat pelanggaran dengan waktu tepat dan memicu peringatan pengawas</label>
              <label class="opt"><input type="radio" name="q3" value="b" /> Tidak ada catatan apa pun</label>
              <label class="opt"><input type="radio" name="q3" value="c" /> Nilai ujian otomatis menjadi 100</label>
            </div>

            <div class="actions">
              <button type="button" class="primary" onclick="submitExam()">Kirim Jawaban Simulasi</button>
            </div>
            <div id="resultBox"></div>
          </form>

          <div class="test-box">
            <strong>Uji Proteksi Pembatasan Browser:</strong><br/>
            Ketuk tautan di bawah untuk membuktikan bahwa ExamGuard memblokir perpindahan ke situs luar dan aplikasi eksternal.
            <div class="test-links">
              <a class="danger-link" href="https://www.google.com">Uji Buka Google (Diblokir)</a>
              <a class="danger-link" href="https://www.youtube.com">Uji Buka YouTube (Diblokir)</a>
            </div>
          </div>

          <script>
            function submitExam() {
              var score = 0;
              var q1 = document.querySelector('input[name="q1"]:checked');
              var q2 = document.querySelector('input[name="q2"]:checked');
              var q3 = document.querySelector('input[name="q3"]:checked');
              if (q1 && q1.value === 'b') score++;
              if (q2 && q2.value === 'c') score++;
              if (q3 && q3.value === 'a') score++;
              var box = document.getElementById('resultBox');
              box.style.display = 'block';
              box.innerHTML = 'Jawaban simulasi berhasil diperiksa! Skor Anda: ' + score + ' / 3 (' + Math.round((score / 3) * 100) + '%).<br/><small>Ketuk tombol "Keluar" di pojok kanan atas dan masukkan PIN Pengawas (default: 123456) untuk mengakhiri sesi dan melihat Laporan Integritas.</small>';
              box.scrollIntoView({ behavior: 'smooth' });
            }
          </script>
        </body>
        </html>
    """.trimIndent()
}
