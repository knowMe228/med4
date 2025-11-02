package com.example.mediaplayerapp;

import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.io.IOException;
import java.util.Locale;

/**
 * MainActivity — основная активность медиаплеера.
 * Использует SurfaceView + MediaPlayer для воспроизведения видео из res/raw (.avi).
 * Поддерживает очередь из 3 видео, управление (Play/Pause, Prev, Next, Loop), SeekBar и Stop All.
 */
public class MainActivity extends AppCompatActivity implements SurfaceHolder.Callback {

    private final int[] videoRes = {R.raw.video1, R.raw.video2, R.raw.video3};
    private final int[] thumbRes = {R.drawable.video1_thumb, R.drawable.video2_thumb, R.drawable.video3_thumb};

    private SurfaceView surfaceView;
    private SurfaceHolder surfaceHolder;
    private ImageView thumbnailImage;
    private ImageButton btnPlayPause, btnPrev, btnNext, btnLoop;
    private Button btnStopAll;
    private SeekBar seekBar;
    private TextView tvCurrentTime, tvDuration, tvDeveloper;

    private MediaPlayer mediaPlayer;
    private Handler handler = new Handler();
    private Runnable updateRunnable;
    private int currentIndex = 0;
    private boolean isLoop = false;
    private boolean userSeeking = false;
    private boolean surfaceReady = false;
    private boolean wasPlayingBeforeSeek = false;

    private static final int SEEK_UPDATE_MS = 500;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        initUi();
        initSurface();
        initUpdateRunnable();
    }

    /** Инициализация UI-элементов и обработчиков (короткий метод) */
    private void initUi() {
        initViews();
        initButtons();
        initSeekBar();
    }

    /** Инициализация ссылок на View */
    private void initViews() {
        surfaceView = findViewById(R.id.surfaceView);
        thumbnailImage = findViewById(R.id.thumbnailImage);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnPrev = findViewById(R.id.btnPrev);
        btnNext = findViewById(R.id.btnNext);
        btnLoop = findViewById(R.id.btnLoop);
        btnStopAll = findViewById(R.id.btnStopAll);
        seekBar = findViewById(R.id.seekBar);
        tvCurrentTime = findViewById(R.id.tvCurrentTime);
        tvDuration = findViewById(R.id.tvDuration);
        tvDeveloper = findViewById(R.id.tvDeveloper);
        tvDeveloper.setText("ФИО_СТУДЕНТА");
    }

    /** Привязка обработчиков кнопок */
    private void initButtons() {
        btnPlayPause.setOnClickListener(v -> togglePlayPause());
        btnPrev.setOnClickListener(v -> playPrevious());
        btnNext.setOnClickListener(v -> playNext());
        btnLoop.setOnClickListener(v -> toggleLoop());
        btnStopAll.setOnClickListener(v -> stopAll());
    }

    /** Инициализация SeekBar и его слушателя */
    private void initSeekBar() {
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar seekBar) {
                userSeeking = true;
                if (mediaPlayer != null) {
                    wasPlayingBeforeSeek = mediaPlayer.isPlaying();
                    if (wasPlayingBeforeSeek) mediaPlayer.pause();
                }
            }
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) tvCurrentTime.setText(formatTime(progress));
            }
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                userSeeking = false;
                if (mediaPlayer != null) {
                    mediaPlayer.seekTo(seekBar.getProgress());
                    if (wasPlayingBeforeSeek) mediaPlayer.start();
                }
            }
        });
    }

    /** Инициализация SurfaceHolder */
    private void initSurface() {
        surfaceHolder = surfaceView.getHolder();
        surfaceHolder.addCallback(this);
    }

    /** Создаёт Runnable для обновления SeekBar */
    private void initUpdateRunnable() {
        updateRunnable = new Runnable() {
            @Override
            public void run() {
                updateSeekUi();
                handler.postDelayed(this, SEEK_UPDATE_MS);
            }
        };
    }

    /** Подготовка MediaPlayer для индекса */
    private void prepareMediaPlayerFor(final int index) {
        releaseMediaPlayerQuietly();
        try {
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDisplay(surfaceHolder);
            AssetFileDescriptor afd = getResources().openRawResourceFd(videoRes[index]);
            mediaPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();

            mediaPlayer.setOnPreparedListener(mp -> handleOnPrepared(mp));

            mediaPlayer.setOnCompletionListener(mp -> onTrackComplete());
            mediaPlayer.prepareAsync();
        } catch (IOException e) { showError("Ошибка при подготовке проигрывателя: " + e.getMessage()); }
        catch (Exception e) { showError("Непредвиденная ошибка: " + e.getMessage()); }
    }

    /** Обработка окончания трека */
    private void onTrackComplete() {
        if (isLoop) {
            if (mediaPlayer != null) { mediaPlayer.seekTo(0); mediaPlayer.start(); }
        } else { playNext(); }
    }

    private void pause() {
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            btnPlayPause.setImageResource(R.drawable.ic_play);
        }
    }

    private void play() {
        if (mediaPlayer != null) {
            mediaPlayer.start();
            btnPlayPause.setImageResource(R.drawable.ic_pause);
            handler.post(updateRunnable);
        } else if (surfaceReady) { prepareMediaPlayerFor(currentIndex); }
    }

    private void togglePlayPause() { if (mediaPlayer != null && mediaPlayer.isPlaying()) pause(); else play(); }

    private void playNext() {
        currentIndex = (currentIndex + 1) % videoRes.length;
        thumbnailImage.setImageResource(thumbRes[currentIndex]);
        if (surfaceReady) prepareMediaPlayerFor(currentIndex);
    }

    private void playPrevious() {
        currentIndex = (currentIndex - 1 + videoRes.length) % videoRes.length;
        thumbnailImage.setImageResource(thumbRes[currentIndex]);
        if (surfaceReady) prepareMediaPlayerFor(currentIndex);
    }

    private void toggleLoop() {
        isLoop = !isLoop;
        btnLoop.setImageResource(isLoop ? R.drawable.ic_loop_on : R.drawable.ic_loop_off);
        if (mediaPlayer != null) mediaPlayer.setLooping(isLoop);
    }

    private void stopAll() {
        if (mediaPlayer != null) {
            try { mediaPlayer.stop(); } catch (IllegalStateException ignored) {}
            mediaPlayer.reset();
            btnPlayPause.setImageResource(R.drawable.ic_play);
            tvCurrentTime.setText(formatTime(0));
            seekBar.setProgress(0);
        }
        handler.removeCallbacks(updateRunnable);
    }

    private void updateSeekUi() {
        if (mediaPlayer != null && !userSeeking) {
            try {
                int pos = mediaPlayer.getCurrentPosition();
                seekBar.setProgress(pos);
                tvCurrentTime.setText(formatTime(pos));
            } catch (IllegalStateException ignored) {}
        }
    }

    /** Обработчик события OnPrepared: обновляет UI и стартует воспроизведение */
    private void handleOnPrepared(MediaPlayer mp) {
        try {
            int duration = mp.getDuration();
            seekBar.setMax(duration);
            tvDuration.setText(formatTime(duration));
            tvCurrentTime.setText(formatTime(0));
            thumbnailImage.setImageResource(thumbRes[currentIndex]);
            mp.start();
            btnPlayPause.setImageResource(R.drawable.ic_pause);
            handler.post(updateRunnable);
        } catch (Exception e) { showError("Ошибка при запуске: " + e.getMessage()); }
    }

    private String formatTime(int ms) {
        int totalSeconds = ms / 1000;
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds);
    }

    private void releaseMediaPlayerQuietly() {
        if (mediaPlayer != null) {
            try { handler.removeCallbacks(updateRunnable); mediaPlayer.reset(); mediaPlayer.release(); }
            catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }

    private void showError(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }

    @Override public void surfaceCreated(SurfaceHolder holder) { surfaceReady = true; thumbnailImage.setImageResource(thumbRes[currentIndex]); prepareMediaPlayerFor(currentIndex); }
    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {}
    @Override public void surfaceDestroyed(SurfaceHolder holder) { surfaceReady = false; pause(); }

    @Override protected void onPause() { super.onPause(); pause(); }
    @Override protected void onStop() { super.onStop(); pause(); }
    @Override protected void onDestroy() { super.onDestroy(); releaseMediaPlayerQuietly(); }
}
