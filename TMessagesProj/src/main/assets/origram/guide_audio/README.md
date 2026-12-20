# Mentor voice references

Zapretka uses six 144-ms ADPCM speech grains extracted from the approved original `rks_speech.mp3`, normalized and edge-faded at 12 kHz, embedded in `CvsZapretkaVoice.java`. This is concatenative pseudo-speech synthesis: text drives the grain sequence, rhythm, punctuation and restrained pitch variation. No external MP3 installation is needed. Pasha's existing formant voice is unchanged. The source excerpts are not complete utterances; the final synthesized voice still requires an on-device audition.
